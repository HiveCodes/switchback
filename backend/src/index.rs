//! A small in-memory S2 cell-range index.
//!
//! The design follows the one in `jamra/s2db` (keys are `cell_id || object_id`; a region query
//! becomes a covering, then merged key ranges, then range scans, then an exact filter). The code
//! here is original and uses the Apache-2.0 `s2` crate for cell maths; it does not use s2db's code.
//!
//! Points are stored as `(leaf cell id, point index)` pairs in one sorted `Vec`, so a range scan is
//! two binary searches plus a linear walk.

use s2::cellid::CellID;
use s2::cellunion::CellUnion;
use s2::latlng::LatLng;
use s2::rect::Rect as S2Rect;
use s2::region::RegionCoverer;

pub const EARTH_RADIUS_M: f64 = 6_371_008.8;
/// Metres per degree of latitude on the sphere used above.
const M_PER_DEG: f64 = EARTH_RADIUS_M * std::f64::consts::PI / 180.0;

/// Covering budget and the finest level a covering cell may have.
const MAX_CELLS: usize = 16;
const MAX_COVER_LEVEL: u8 = 16;
/// Ranges separated by at most this many leaf ids are merged into one scan.
/// One level-16 cell spans `2 * 4^14` ids, so this tolerates a gap of 4 such cells.
const MERGE_GAP: u64 = 4 * 2 * (1u64 << 28);

/// Great-circle distance in metres (haversine), same formula as the Android app.
pub fn haversine_m(a_lat: f64, a_lng: f64, b_lat: f64, b_lng: f64) -> f64 {
    let d_lat = (b_lat - a_lat).to_radians();
    let d_lng = (b_lng - a_lng).to_radians();
    let h = (d_lat / 2.0).sin().powi(2)
        + a_lat.to_radians().cos() * b_lat.to_radians().cos() * (d_lng / 2.0).sin().powi(2);
    2.0 * EARTH_RADIUS_M * h.sqrt().asin()
}

/// A lat/lng rectangle in degrees. `min_lng > max_lng` means it crosses the antimeridian.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct GeoRect {
    pub min_lat: f64,
    pub min_lng: f64,
    pub max_lat: f64,
    pub max_lng: f64,
}

impl GeoRect {
    /// The rectangle as one or two non-wrapping pieces.
    pub fn pieces(&self) -> Vec<GeoRect> {
        if self.min_lng > self.max_lng {
            vec![
                GeoRect {
                    max_lng: 180.0,
                    ..*self
                },
                GeoRect {
                    min_lng: -180.0,
                    ..*self
                },
            ]
        } else {
            vec![*self]
        }
    }

    pub fn contains(&self, lat: f64, lng: f64) -> bool {
        let lat_ok = lat >= self.min_lat && lat <= self.max_lat;
        let lng_ok = if self.min_lng > self.max_lng {
            lng >= self.min_lng || lng <= self.max_lng
        } else {
            lng >= self.min_lng && lng <= self.max_lng
        };
        lat_ok && lng_ok
    }

    /// A rectangle that contains every point within `radius_m` of the centre.
    pub fn around(lat: f64, lng: f64, radius_m: f64) -> GeoRect {
        let d_lat = radius_m / M_PER_DEG * 1.001;
        let min_lat = (lat - d_lat).max(-90.0);
        let max_lat = (lat + d_lat).min(90.0);
        // Longitude degrees shrink with latitude; use the widest latitude touched.
        let widest = min_lat.abs().max(max_lat.abs());
        let cos = widest.to_radians().cos();
        if cos < 1e-6 || d_lat / cos >= 180.0 {
            return GeoRect {
                min_lat,
                min_lng: -180.0,
                max_lat,
                max_lng: 180.0,
            };
        }
        let d_lng = d_lat / cos;
        let wrap = |l: f64| {
            if l > 180.0 {
                l - 360.0
            } else if l < -180.0 {
                l + 360.0
            } else {
                l
            }
        };
        GeoRect {
            min_lat,
            min_lng: wrap(lng - d_lng),
            max_lat,
            max_lng: wrap(lng + d_lng),
        }
    }

    /// The same rectangle grown by `meters` on every side.
    pub fn grown(&self, meters: f64) -> GeoRect {
        let d_lat = meters / M_PER_DEG;
        let min_lat = (self.min_lat - d_lat).max(-90.0);
        let max_lat = (self.max_lat + d_lat).min(90.0);
        let cos = min_lat
            .abs()
            .max(max_lat.abs())
            .to_radians()
            .cos()
            .max(1e-6);
        let d_lng = d_lat / cos;
        let wraps = self.min_lng > self.max_lng;
        let width = if wraps {
            self.max_lng + 360.0 - self.min_lng
        } else {
            self.max_lng - self.min_lng
        };
        if width + 2.0 * d_lng >= 360.0 {
            return GeoRect {
                min_lat,
                min_lng: -180.0,
                max_lat,
                max_lng: 180.0,
            };
        }
        let wrap = |l: f64| {
            if l > 180.0 {
                l - 360.0
            } else if l < -180.0 {
                l + 360.0
            } else {
                l
            }
        };
        GeoRect {
            min_lat,
            min_lng: wrap(self.min_lng - d_lng),
            max_lat,
            max_lng: wrap(self.max_lng + d_lng),
        }
    }
}

/// An indexed point. `id` is the caller's object id (for trails: the trail's position).
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Point {
    pub lat: f64,
    pub lng: f64,
    pub id: u32,
}

pub struct SpatialIndex {
    /// Sorted `(leaf cell id, index into points)`: the `cell_id || object_id` key space.
    keys: Vec<(u64, u32)>,
    points: Vec<Point>,
}

fn leaf(lat: f64, lng: f64) -> u64 {
    CellID::from(LatLng::from_degrees(lat, lng)).0
}

impl SpatialIndex {
    pub fn build(points: Vec<Point>) -> Self {
        let mut keys: Vec<(u64, u32)> = points
            .iter()
            .enumerate()
            .map(|(i, p)| (leaf(p.lat, p.lng), i as u32))
            .collect();
        keys.sort_unstable();
        SpatialIndex { keys, points }
    }

    pub fn len(&self) -> usize {
        self.points.len()
    }

    pub fn is_empty(&self) -> bool {
        self.points.is_empty()
    }

    /// Merged, inclusive leaf-id ranges covering the rectangle.
    pub fn ranges(rect: &GeoRect) -> Vec<(u64, u64)> {
        let coverer = RegionCoverer {
            min_level: 0,
            max_level: MAX_COVER_LEVEL,
            level_mod: 1,
            max_cells: MAX_CELLS,
        };
        let mut cells = Vec::new();
        for p in rect.pieces() {
            let r = S2Rect::from_degrees(p.min_lat, p.min_lng, p.max_lat, p.max_lng);
            cells.extend(coverer.covering(&r).0);
        }
        let mut union = CellUnion(cells);
        union.normalize();
        let mut out: Vec<(u64, u64)> = Vec::new();
        for c in &union.0 {
            let (lo, hi) = (c.range_min().0, c.range_max().0);
            match out.last_mut() {
                Some(last) if lo <= last.1.saturating_add(2).saturating_add(MERGE_GAP) => {
                    last.1 = last.1.max(hi)
                }
                _ => out.push((lo, hi)),
            }
        }
        out
    }

    /// Every point inside the rectangle (exact test after the range scans).
    pub fn within_rect(&self, rect: &GeoRect) -> Vec<Point> {
        let mut out = Vec::new();
        for (lo, hi) in Self::ranges(rect) {
            let start = self.keys.partition_point(|k| k.0 < lo);
            for &(cell, idx) in &self.keys[start..] {
                if cell > hi {
                    break;
                }
                let p = self.points[idx as usize];
                if rect.contains(p.lat, p.lng) {
                    out.push(p);
                }
            }
        }
        out
    }

    /// Every point within `radius_m` of the centre, with its distance in metres (unsorted).
    pub fn within_radius(&self, lat: f64, lng: f64, radius_m: f64) -> Vec<(Point, f64)> {
        self.within_rect(&GeoRect::around(lat, lng, radius_m))
            .into_iter()
            .filter_map(|p| {
                let d = haversine_m(lat, lng, p.lat, p.lng);
                (d <= radius_m).then_some((p, d))
            })
            .collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Small deterministic generator so the tests need no extra dependency.
    struct Lcg(u64);
    impl Lcg {
        fn next(&mut self) -> f64 {
            self.0 = self
                .0
                .wrapping_mul(6364136223846793005)
                .wrapping_add(1442695040888963407);
            ((self.0 >> 11) as f64) / ((1u64 << 53) as f64)
        }
        fn range(&mut self, lo: f64, hi: f64) -> f64 {
            lo + self.next() * (hi - lo)
        }
    }

    fn random_points(rng: &mut Lcg, n: usize, lat: (f64, f64), lng: (f64, f64)) -> Vec<Point> {
        (0..n)
            .map(|i| Point {
                lat: rng.range(lat.0, lat.1),
                lng: rng.range(lng.0, lng.1),
                id: i as u32,
            })
            .collect()
    }

    fn sorted_ids(mut v: Vec<u32>) -> Vec<u32> {
        v.sort_unstable();
        v
    }

    #[test]
    fn radius_matches_brute_force() {
        let mut rng = Lcg(7);
        let pts = random_points(&mut rng, 5000, (36.0, 38.0), (-123.0, -121.0));
        let index = SpatialIndex::build(pts.clone());
        for _ in 0..200 {
            let (lat, lng) = (rng.range(35.5, 38.5), rng.range(-123.5, -120.5));
            let radius = rng.range(50.0, 60_000.0);
            let got = sorted_ids(
                index
                    .within_radius(lat, lng, radius)
                    .iter()
                    .map(|(p, _)| p.id)
                    .collect(),
            );
            let want = sorted_ids(
                pts.iter()
                    .filter(|p| haversine_m(lat, lng, p.lat, p.lng) <= radius)
                    .map(|p| p.id)
                    .collect(),
            );
            assert_eq!(got, want, "centre {lat},{lng} radius {radius}");
        }
    }

    #[test]
    fn rect_matches_brute_force() {
        let mut rng = Lcg(11);
        let pts = random_points(&mut rng, 5000, (-10.0, 10.0), (-10.0, 10.0));
        let index = SpatialIndex::build(pts.clone());
        for _ in 0..200 {
            let (a, b) = (rng.range(-11.0, 11.0), rng.range(-11.0, 11.0));
            let (c, d) = (rng.range(-11.0, 11.0), rng.range(-11.0, 11.0));
            let rect = GeoRect {
                min_lat: a.min(b),
                max_lat: a.max(b),
                min_lng: c.min(d),
                max_lng: c.max(d),
            };
            let got = sorted_ids(index.within_rect(&rect).iter().map(|p| p.id).collect());
            let want = sorted_ids(
                pts.iter()
                    .filter(|p| rect.contains(p.lat, p.lng))
                    .map(|p| p.id)
                    .collect(),
            );
            assert_eq!(got, want, "{rect:?}");
        }
    }

    #[test]
    fn antimeridian_rect_and_radius() {
        let mut rng = Lcg(3);
        let mut pts = random_points(&mut rng, 2000, (-5.0, 5.0), (175.0, 180.0));
        pts.extend(
            random_points(&mut rng, 2000, (-5.0, 5.0), (-180.0, -175.0))
                .into_iter()
                .map(|p| Point {
                    id: p.id + 2000,
                    ..p
                }),
        );
        let index = SpatialIndex::build(pts.clone());
        let rect = GeoRect {
            min_lat: -2.0,
            max_lat: 3.0,
            min_lng: 177.0,
            max_lng: -178.0,
        };
        let got = sorted_ids(index.within_rect(&rect).iter().map(|p| p.id).collect());
        let want = sorted_ids(
            pts.iter()
                .filter(|p| rect.contains(p.lat, p.lng))
                .map(|p| p.id)
                .collect(),
        );
        assert!(!want.is_empty());
        assert_eq!(got, want);

        let got = sorted_ids(
            index
                .within_radius(0.5, 179.9, 150_000.0)
                .iter()
                .map(|(p, _)| p.id)
                .collect(),
        );
        let want = sorted_ids(
            pts.iter()
                .filter(|p| haversine_m(0.5, 179.9, p.lat, p.lng) <= 150_000.0)
                .map(|p| p.id)
                .collect(),
        );
        assert!(!want.is_empty());
        assert_eq!(got, want);
    }

    #[test]
    fn radius_near_pole_and_empty_index() {
        let mut rng = Lcg(5);
        let pts = random_points(&mut rng, 2000, (85.0, 90.0), (-180.0, 180.0));
        let index = SpatialIndex::build(pts.clone());
        let got = sorted_ids(
            index
                .within_radius(89.5, 20.0, 200_000.0)
                .iter()
                .map(|(p, _)| p.id)
                .collect(),
        );
        let want = sorted_ids(
            pts.iter()
                .filter(|p| haversine_m(89.5, 20.0, p.lat, p.lng) <= 200_000.0)
                .map(|p| p.id)
                .collect(),
        );
        assert!(!want.is_empty());
        assert_eq!(got, want);
        assert!(SpatialIndex::build(vec![])
            .within_radius(0.0, 0.0, 1000.0)
            .is_empty());
    }

    #[test]
    fn grown_rect_contains_original_margin() {
        let r = GeoRect {
            min_lat: 10.0,
            max_lat: 11.0,
            min_lng: 20.0,
            max_lng: 21.0,
        }
        .grown(100.0);
        assert!(r.contains(9.9995, 19.9995));
        assert!(r.contains(11.0005, 21.0005));
    }

    #[test]
    fn haversine_known_distance() {
        // One degree of latitude is about 111.2 km.
        let d = haversine_m(0.0, 0.0, 1.0, 0.0);
        assert!((d - 111_195.0).abs() < 50.0, "{d}");
    }
}

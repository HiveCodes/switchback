//! Trail types matching `data/SCHEMA.md`, and the summary view returned by list endpoints.

use serde::{Deserialize, Serialize};

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum Difficulty {
    Easy,
    Moderate,
    Hard,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum RouteType {
    Loop,
    OutAndBack,
    PointToPoint,
}

#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize)]
pub struct LatLng {
    pub lat: f64,
    pub lng: f64,
}

#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ElevationPoint {
    pub distance_meters: f64,
    pub elevation_meters: f64,
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Trail {
    pub id: String,
    pub name: String,
    #[serde(default)]
    pub region: String,
    #[serde(default)]
    pub summary: String,
    pub difficulty: Difficulty,
    pub route_type: RouteType,
    pub length_meters: f64,
    pub elevation_gain_meters: f64,
    #[serde(default)]
    pub min_elevation_meters: f64,
    #[serde(default)]
    pub max_elevation_meters: f64,
    #[serde(default)]
    pub estimated_minutes: u32,
    pub trailhead: LatLng,
    #[serde(default)]
    pub path: Vec<LatLng>,
    #[serde(default)]
    pub elevation_profile: Vec<ElevationPoint>,
    #[serde(default)]
    pub tags: Vec<String>,
    #[serde(default)]
    pub source: String,
}

/// A trail without `path` and `elevationProfile`.
#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct TrailSummary<'a> {
    pub id: &'a str,
    pub name: &'a str,
    pub region: &'a str,
    pub summary: &'a str,
    pub difficulty: Difficulty,
    pub route_type: RouteType,
    pub length_meters: f64,
    pub elevation_gain_meters: f64,
    pub min_elevation_meters: f64,
    pub max_elevation_meters: f64,
    pub estimated_minutes: u32,
    pub trailhead: LatLng,
    pub tags: &'a [String],
    pub source: &'a str,
}

impl<'a> From<&'a Trail> for TrailSummary<'a> {
    fn from(t: &'a Trail) -> Self {
        TrailSummary {
            id: &t.id,
            name: &t.name,
            region: &t.region,
            summary: &t.summary,
            difficulty: t.difficulty,
            route_type: t.route_type,
            length_meters: t.length_meters,
            elevation_gain_meters: t.elevation_gain_meters,
            min_elevation_meters: t.min_elevation_meters,
            max_elevation_meters: t.max_elevation_meters,
            estimated_minutes: t.estimated_minutes,
            trailhead: t.trailhead,
            tags: &t.tags,
            source: &t.source,
        }
    }
}

/// The top-level `trails.json` document.
#[derive(Debug, Deserialize)]
pub struct Bundle {
    #[serde(default)]
    pub version: u32,
    #[serde(default)]
    pub attribution: String,
    pub trails: Vec<Trail>,
}

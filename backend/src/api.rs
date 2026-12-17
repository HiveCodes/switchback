//! HTTP layer: routes, query parsing and validation, JSON errors.

use std::collections::HashSet;
use std::sync::Arc;

use axum::extract::{FromRequestParts, Path, State};
use axum::http::request::Parts;
use axum::http::StatusCode;
use axum::response::{IntoResponse, Response};
use axum::routing::get;
use axum::{Json, Router};
use serde::de::DeserializeOwned;
use serde::{Deserialize, Serialize};
use tower_http::cors::{Any, CorsLayer};

use crate::catalog::{Catalog, Filter, Hit, Near, Sort};
use crate::index::GeoRect;
use crate::model::{Difficulty, RouteType, Trail, TrailSummary};

const DEFAULT_LIMIT: usize = 20;
const MAX_LIMIT: usize = 100;
const DEFAULT_RADIUS_M: f64 = 25_000.0;
const MAX_RADIUS_M: f64 = 500_000.0;
const MAX_BBOX_LIMIT: usize = 1000;

pub type AppState = Arc<Catalog>;

pub fn router(catalog: Catalog) -> Router {
    Router::new()
        .route("/v1/health", get(health))
        .route("/v1/trails/nearby", get(nearby))
        .route("/v1/trails/search", get(search))
        .route("/v1/trails/bbox", get(bbox))
        .route("/v1/trails/{id}", get(trail_by_id))
        .fallback(not_found)
        .layer(
            CorsLayer::new()
                .allow_origin(Any)
                .allow_methods(Any)
                .allow_headers(Any),
        )
        .with_state(Arc::new(catalog))
}

// ---- errors ----

#[derive(Debug)]
pub struct ApiError {
    status: StatusCode,
    code: &'static str,
    message: String,
}

impl ApiError {
    fn bad_request(message: impl Into<String>) -> Self {
        ApiError {
            status: StatusCode::BAD_REQUEST,
            code: "bad_request",
            message: message.into(),
        }
    }
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let body = serde_json::json!({ "error": { "code": self.code, "message": self.message } });
        (self.status, Json(body)).into_response()
    }
}

async fn not_found() -> ApiError {
    ApiError {
        status: StatusCode::NOT_FOUND,
        code: "not_found",
        message: "no such route".into(),
    }
}

/// `Query` that reports malformed parameters as a JSON 400.
struct Q<T>(T);

impl<T: DeserializeOwned, S: Send + Sync> FromRequestParts<S> for Q<T> {
    type Rejection = ApiError;
    async fn from_request_parts(parts: &mut Parts, _: &S) -> Result<Self, ApiError> {
        axum::extract::Query::<T>::try_from_uri(&parts.uri)
            .map(|q| Q(q.0))
            .map_err(|e| ApiError::bad_request(e.body_text()))
    }
}

// ---- responses ----

#[derive(Serialize)]
#[serde(untagged)]
enum View<'a> {
    Summary(TrailSummary<'a>),
    Full(&'a Trail),
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct Item<'a> {
    #[serde(flatten)]
    trail: View<'a>,
    #[serde(skip_serializing_if = "Option::is_none")]
    distance_meters: Option<f64>,
}

#[derive(Serialize)]
struct ListResponse<'a> {
    count: usize,
    results: Vec<Item<'a>>,
}

fn list(hits: Vec<Hit<'_>>, full: bool) -> Json<ListResponse<'_>> {
    let results: Vec<Item> = hits
        .into_iter()
        .map(|h| Item {
            trail: if full {
                View::Full(h.trail)
            } else {
                View::Summary(h.trail.into())
            },
            distance_meters: h.distance_m.map(|d| (d * 10.0).round() / 10.0),
        })
        .collect();
    Json(ListResponse {
        count: results.len(),
        results,
    })
}

// ---- validation helpers ----

fn check_lat_lng(lat: f64, lng: f64) -> Result<(), ApiError> {
    if !(-90.0..=90.0).contains(&lat) || !lat.is_finite() {
        return Err(ApiError::bad_request("lat must be a number in [-90, 90]"));
    }
    if !(-180.0..=180.0).contains(&lng) || !lng.is_finite() {
        return Err(ApiError::bad_request("lng must be a number in [-180, 180]"));
    }
    Ok(())
}

fn limit_of(limit: Option<usize>, max: usize) -> Result<usize, ApiError> {
    match limit {
        None => Ok(DEFAULT_LIMIT.min(max)),
        Some(l) if (1..=max).contains(&l) => Ok(l),
        Some(_) => Err(ApiError::bad_request(format!(
            "limit must be between 1 and {max}"
        ))),
    }
}

fn non_negative(name: &str, v: Option<f64>) -> Result<Option<f64>, ApiError> {
    match v {
        Some(x) if !x.is_finite() || x < 0.0 => Err(ApiError::bad_request(format!(
            "{name} must be a non-negative number"
        ))),
        other => Ok(other),
    }
}

fn csv<T>(
    raw: Option<&str>,
    what: &str,
    parse: impl Fn(&str) -> Option<T>,
) -> Result<Vec<T>, ApiError> {
    raw.map(|s| {
        s.split(',')
            .map(str::trim)
            .filter(|p| !p.is_empty())
            .map(|p| parse(p).ok_or_else(|| ApiError::bad_request(format!("unknown {what}: {p}"))))
            .collect()
    })
    .unwrap_or(Ok(Vec::new()))
}

// ---- handlers ----

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct Health {
    status: &'static str,
    trails: usize,
    indexed_points: usize,
    attribution: String,
}

async fn health(State(c): State<AppState>) -> Json<Health> {
    Json(Health {
        status: "ok",
        trails: c.trails.len(),
        indexed_points: c.indexed_points(),
        attribution: c.attribution.clone(),
    })
}

#[derive(Deserialize)]
struct NearbyParams {
    lat: Option<f64>,
    lng: Option<f64>,
    radius_m: Option<f64>,
    limit: Option<usize>,
    #[serde(default)]
    full: bool,
}

async fn nearby(State(c): State<AppState>, Q(p): Q<NearbyParams>) -> Result<Response, ApiError> {
    let (Some(lat), Some(lng)) = (p.lat, p.lng) else {
        return Err(ApiError::bad_request("lat and lng are required"));
    };
    check_lat_lng(lat, lng)?;
    let radius = p.radius_m.unwrap_or(DEFAULT_RADIUS_M);
    if !(radius > 0.0 && radius <= MAX_RADIUS_M) {
        return Err(ApiError::bad_request(format!(
            "radius_m must be in (0, {MAX_RADIUS_M}]"
        )));
    }
    let limit = limit_of(p.limit, MAX_LIMIT)?;
    Ok(list(c.nearby(lat, lng, radius, limit), p.full).into_response())
}

#[derive(Deserialize)]
struct SearchParams {
    q: Option<String>,
    /// Comma-separated: `easy,moderate`.
    difficulty: Option<String>,
    /// Comma-separated: `loop,out_and_back`.
    route_type: Option<String>,
    /// Comma-separated; a trail must have all of them.
    tags: Option<String>,
    min_length_m: Option<f64>,
    max_length_m: Option<f64>,
    max_gain_m: Option<f64>,
    lat: Option<f64>,
    lng: Option<f64>,
    radius_m: Option<f64>,
    sort: Option<String>,
    limit: Option<usize>,
    #[serde(default)]
    full: bool,
}

async fn search(State(c): State<AppState>, Q(p): Q<SearchParams>) -> Result<Response, ApiError> {
    let near = match (p.lat, p.lng) {
        (Some(lat), Some(lng)) => {
            check_lat_lng(lat, lng)?;
            Some(Near { lat, lng })
        }
        (None, None) => None,
        _ => return Err(ApiError::bad_request("lat and lng must be given together")),
    };
    if p.radius_m.is_some() && near.is_none() {
        return Err(ApiError::bad_request("radius_m needs lat and lng"));
    }
    let difficulties: HashSet<Difficulty> =
        csv(p.difficulty.as_deref(), "difficulty", |s| match s {
            "easy" => Some(Difficulty::Easy),
            "moderate" => Some(Difficulty::Moderate),
            "hard" => Some(Difficulty::Hard),
            _ => None,
        })?
        .into_iter()
        .collect();
    let route_types: HashSet<RouteType> =
        csv(p.route_type.as_deref(), "route_type", |s| match s {
            "loop" => Some(RouteType::Loop),
            "out_and_back" => Some(RouteType::OutAndBack),
            "point_to_point" => Some(RouteType::PointToPoint),
            _ => None,
        })?
        .into_iter()
        .collect();
    let sort = match p.sort.as_deref() {
        None | Some("relevance") => Sort::Relevance,
        Some("distance") => Sort::Distance,
        Some("length") => Sort::Length,
        Some("elevation_gain") => Sort::ElevationGain,
        Some("name") => Sort::Name,
        Some(other) => return Err(ApiError::bad_request(format!("unknown sort: {other}"))),
    };
    if sort == Sort::Distance && near.is_none() {
        return Err(ApiError::bad_request("sort=distance needs lat and lng"));
    }
    let filter = Filter {
        query: p.q.unwrap_or_default(),
        difficulties,
        route_types,
        min_length_m: non_negative("min_length_m", p.min_length_m)?,
        max_length_m: non_negative("max_length_m", p.max_length_m)?,
        max_gain_m: non_negative("max_gain_m", p.max_gain_m)?,
        tags: csv(p.tags.as_deref(), "tag", |s| Some(s.to_string()))?,
        near,
        radius_m: non_negative("radius_m", p.radius_m)?,
        sort,
    };
    let limit = limit_of(p.limit, MAX_LIMIT)?;
    Ok(list(c.search(&filter, limit), p.full).into_response())
}

#[derive(Deserialize)]
struct BboxParams {
    min_lat: Option<f64>,
    min_lng: Option<f64>,
    max_lat: Option<f64>,
    max_lng: Option<f64>,
    limit: Option<usize>,
    #[serde(default)]
    full: bool,
}

async fn bbox(State(c): State<AppState>, Q(p): Q<BboxParams>) -> Result<Response, ApiError> {
    let (Some(min_lat), Some(min_lng), Some(max_lat), Some(max_lng)) =
        (p.min_lat, p.min_lng, p.max_lat, p.max_lng)
    else {
        return Err(ApiError::bad_request(
            "min_lat, min_lng, max_lat and max_lng are required",
        ));
    };
    check_lat_lng(min_lat, min_lng)?;
    check_lat_lng(max_lat, max_lng)?;
    if min_lat > max_lat {
        return Err(ApiError::bad_request("min_lat must be <= max_lat"));
    }
    let limit = match p.limit {
        None => MAX_BBOX_LIMIT,
        some => limit_of(some, MAX_BBOX_LIMIT)?,
    };
    let rect = GeoRect {
        min_lat,
        min_lng,
        max_lat,
        max_lng,
    };
    Ok(list(c.bbox(&rect, limit), p.full).into_response())
}

async fn trail_by_id(
    State(c): State<AppState>,
    Path(id): Path<String>,
) -> Result<Json<Trail>, ApiError> {
    c.get(&id).cloned().map(Json).ok_or(ApiError {
        status: StatusCode::NOT_FOUND,
        code: "not_found",
        message: format!("no trail with id {id}"),
    })
}

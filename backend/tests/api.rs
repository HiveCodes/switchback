//! Hits the router with the real bundled dataset (`data/bundle/trails.json`).

use axum::body::Body;
use axum::http::{Request, StatusCode};
use axum::Router;
use http_body_util::BodyExt;
use serde_json::Value;
use switchback_api::api::router;
use switchback_api::catalog::Catalog;
use tower::ServiceExt;

fn dataset() -> std::path::PathBuf {
    std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("../data/bundle/trails.json")
}

fn app() -> Router {
    router(Catalog::load(&dataset()).expect("bundled dataset loads"))
}

async fn get(uri: &str) -> (StatusCode, Value, axum::http::HeaderMap) {
    let res = app()
        .oneshot(Request::get(uri).body(Body::empty()).unwrap())
        .await
        .unwrap();
    let status = res.status();
    let headers = res.headers().clone();
    let bytes = res.into_body().collect().await.unwrap().to_bytes();
    (
        status,
        serde_json::from_slice(&bytes).expect("json body"),
        headers,
    )
}

fn all_trails() -> Vec<Value> {
    let raw: Value = serde_json::from_slice(&std::fs::read(dataset()).unwrap()).unwrap();
    raw["trails"].as_array().unwrap().clone()
}

#[tokio::test]
async fn health_reports_dataset_size() {
    let (status, body, headers) = get("/v1/health").await;
    assert_eq!(status, StatusCode::OK);
    assert_eq!(body["status"], "ok");
    assert_eq!(
        body["trails"].as_u64().unwrap() as usize,
        all_trails().len()
    );
    assert!(body["indexedPoints"].as_u64().unwrap() >= body["trails"].as_u64().unwrap());
    assert_eq!(headers["access-control-allow-origin"], "*");
}

#[tokio::test]
async fn cors_preflight_is_answered() {
    let req = Request::options("/v1/trails/search")
        .header("origin", "https://example.org")
        .header("access-control-request-method", "GET")
        .body(Body::empty())
        .unwrap();
    let res = app().oneshot(req).await.unwrap();
    assert!(res.status().is_success());
    assert!(res.headers().contains_key("access-control-allow-origin"));
}

#[tokio::test]
async fn trail_by_id_returns_full_trail() {
    let trails = all_trails();
    let first = &trails[0];
    let (status, body, _) = get(&format!("/v1/trails/{}", first["id"].as_str().unwrap())).await;
    assert_eq!(status, StatusCode::OK);
    assert_eq!(body["name"], first["name"]);
    assert_eq!(
        body["path"].as_array().unwrap().len(),
        first["path"].as_array().unwrap().len()
    );
    assert!(body.get("elevationProfile").is_some());
}

#[tokio::test]
async fn unknown_id_and_route_are_json_404() {
    let (status, body, _) = get("/v1/trails/does-not-exist").await;
    assert_eq!(status, StatusCode::NOT_FOUND);
    assert_eq!(body["error"]["code"], "not_found");
    let (status, body, _) = get("/nope").await;
    assert_eq!(status, StatusCode::NOT_FOUND);
    assert!(body["error"]["message"].is_string());
}

#[tokio::test]
async fn nearby_returns_summaries_sorted_by_distance() {
    let trails = all_trails();
    let th = &trails[0]["trailhead"];
    let uri = format!(
        "/v1/trails/nearby?lat={}&lng={}&radius_m=500000&limit=50",
        th["lat"], th["lng"]
    );
    let (status, body, _) = get(&uri).await;
    assert_eq!(status, StatusCode::OK);
    let results = body["results"].as_array().unwrap();
    assert_eq!(body["count"].as_u64().unwrap() as usize, results.len());
    assert!(!results.is_empty());
    // The query point is a trailhead, so that trail is at distance 0 and listed first.
    assert!(results[0]["distanceMeters"].as_f64().unwrap() < 1.0);
    let d: Vec<f64> = results
        .iter()
        .map(|r| r["distanceMeters"].as_f64().unwrap())
        .collect();
    assert!(d.windows(2).all(|w| w[0] <= w[1]));
    assert!(results[0].get("path").is_none());
    assert!(results[0].get("elevationProfile").is_none());
}

#[tokio::test]
async fn nearby_full_includes_path() {
    let trails = all_trails();
    let th = &trails[0]["trailhead"];
    let uri = format!(
        "/v1/trails/nearby?lat={}&lng={}&limit=1&full=true",
        th["lat"], th["lng"]
    );
    let (_, body, _) = get(&uri).await;
    assert!(body["results"][0].get("path").is_some());
}

#[tokio::test]
async fn nearby_far_from_everything_is_empty() {
    let (status, body, _) = get("/v1/trails/nearby?lat=-77.8&lng=166.7&radius_m=1000").await;
    assert_eq!(status, StatusCode::OK);
    assert_eq!(body["count"], 0);
}

#[tokio::test]
async fn search_without_filters_lists_everything_by_name() {
    let (status, body, _) = get("/v1/trails/search?limit=100").await;
    assert_eq!(status, StatusCode::OK);
    let n = all_trails().len().min(100);
    assert_eq!(body["count"].as_u64().unwrap() as usize, n);
    let names: Vec<&str> = body["results"]
        .as_array()
        .unwrap()
        .iter()
        .map(|r| r["name"].as_str().unwrap())
        .collect();
    let mut sorted = names.clone();
    sorted.sort();
    assert_eq!(names, sorted);
}

#[tokio::test]
async fn search_filters_agree_with_the_dataset() {
    let trails = all_trails();
    let t = &trails[0];
    let difficulty = t["difficulty"].as_str().unwrap();
    let max_len = t["lengthMeters"].as_f64().unwrap();
    let uri = format!("/v1/trails/search?difficulty={difficulty}&max_length_m={max_len}&limit=100");
    let (_, body, _) = get(&uri).await;
    let want = trails
        .iter()
        .filter(|x| x["difficulty"] == difficulty && x["lengthMeters"].as_f64().unwrap() <= max_len)
        .count()
        .min(100);
    assert_eq!(body["count"].as_u64().unwrap() as usize, want);
    assert!(body["results"]
        .as_array()
        .unwrap()
        .iter()
        .any(|r| r["id"] == t["id"]));

    let name = t["name"].as_str().unwrap().to_uppercase();
    let (_, body, _) = get(&format!("/v1/trails/search?q={}", name.replace(' ', "%20"))).await;
    assert!(body["results"]
        .as_array()
        .unwrap()
        .iter()
        .any(|r| r["id"] == t["id"]));
}

#[tokio::test]
async fn search_near_adds_distance_and_sorts() {
    let trails = all_trails();
    let th = &trails[0]["trailhead"];
    let (status, body, _) = get(&format!(
        "/v1/trails/search?lat={}&lng={}&limit=100",
        th["lat"], th["lng"]
    ))
    .await;
    assert_eq!(status, StatusCode::OK);
    let d: Vec<f64> = body["results"]
        .as_array()
        .unwrap()
        .iter()
        .map(|r| r["distanceMeters"].as_f64().unwrap())
        .collect();
    assert!(d.windows(2).all(|w| w[0] <= w[1]));
}

#[tokio::test]
async fn bbox_around_a_trail_finds_it() {
    let trails = all_trails();
    let t = &trails[0];
    let (lat, lng) = (
        t["trailhead"]["lat"].as_f64().unwrap(),
        t["trailhead"]["lng"].as_f64().unwrap(),
    );
    let uri = format!(
        "/v1/trails/bbox?min_lat={}&min_lng={}&max_lat={}&max_lng={}",
        lat - 0.01,
        lng - 0.01,
        lat + 0.01,
        lng + 0.01
    );
    let (status, body, _) = get(&uri).await;
    assert_eq!(status, StatusCode::OK);
    assert!(body["results"]
        .as_array()
        .unwrap()
        .iter()
        .any(|r| r["id"] == t["id"]));
}

#[tokio::test]
async fn bad_parameters_are_json_400() {
    for uri in [
        "/v1/trails/nearby",
        "/v1/trails/nearby?lat=abc&lng=1",
        "/v1/trails/nearby?lat=95&lng=1",
        "/v1/trails/nearby?lat=1&lng=1&radius_m=-5",
        "/v1/trails/nearby?lat=1&lng=1&limit=0",
        "/v1/trails/search?difficulty=extreme",
        "/v1/trails/search?lat=1",
        "/v1/trails/search?sort=distance",
        "/v1/trails/bbox?min_lat=2&max_lat=1&min_lng=0&max_lng=1",
        "/v1/trails/bbox?min_lat=1",
    ] {
        let (status, body, _) = get(uri).await;
        assert_eq!(status, StatusCode::BAD_REQUEST, "{uri}");
        assert_eq!(body["error"]["code"], "bad_request", "{uri}");
        assert!(body["error"]["message"].is_string(), "{uri}");
    }
}

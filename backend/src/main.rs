use std::net::SocketAddr;
use std::path::PathBuf;

use clap::Parser;
use switchback_api::api::router;
use switchback_api::catalog::Catalog;

/// Optional Switchback trail search API.
#[derive(Parser)]
struct Args {
    /// Path to trails.json (the schema in data/SCHEMA.md).
    #[arg(
        long,
        env = "SWITCHBACK_DATA",
        default_value = "../data/bundle/trails.json"
    )]
    data: PathBuf,
    /// Address to listen on.
    #[arg(long, env = "SWITCHBACK_ADDR", default_value = "0.0.0.0:8080")]
    addr: SocketAddr,
}

#[tokio::main]
async fn main() {
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_default_env().unwrap_or_else(|_| "info".into()),
        )
        .init();
    let args = Args::parse();
    let catalog = match Catalog::load(&args.data) {
        Ok(c) => c,
        Err(e) => {
            eprintln!("error: {e}");
            std::process::exit(1);
        }
    };
    tracing::info!(
        trails = catalog.trails.len(),
        indexed_points = catalog.indexed_points(),
        "dataset loaded"
    );
    let app = router(catalog).layer(tower_http::trace::TraceLayer::new_for_http());
    let listener = match tokio::net::TcpListener::bind(args.addr).await {
        Ok(l) => l,
        Err(e) => {
            eprintln!("error: cannot listen on {}: {e}", args.addr);
            std::process::exit(1);
        }
    };
    tracing::info!("listening on http://{}", args.addr);
    axum::serve(listener, app)
        .with_graceful_shutdown(async {
            let _ = tokio::signal::ctrl_c().await;
        })
        .await
        .expect("server error");
}

# Build from the repository root so the bundled dataset is in the context:
#   docker build -f backend/Dockerfile -t switchback-api .
#   docker run --rm -p 8080:8080 switchback-api
# On a small builder: docker build --build-arg CARGO_BUILD_JOBS=2 ...

FROM rust:1-slim-bookworm AS build
ARG CARGO_BUILD_JOBS=2
ENV CARGO_BUILD_JOBS=${CARGO_BUILD_JOBS}
WORKDIR /src/backend

# Dependencies first, so source edits do not rebuild them.
COPY backend/Cargo.toml backend/Cargo.lock ./
RUN mkdir src && echo 'fn main() {}' > src/main.rs && touch src/lib.rs \
    && cargo build --release --locked \
    && rm -rf src target/release/switchback-api* target/release/deps/switchback_api* target/release/.fingerprint/switchback-api*

COPY backend/src ./src
RUN cargo build --release --locked

FROM debian:bookworm-slim
RUN useradd --system --no-create-home --uid 10001 switchback
COPY --from=build /src/backend/target/release/switchback-api /usr/local/bin/switchback-api
COPY data/bundle/trails.json /data/trails.json
ENV SWITCHBACK_DATA=/data/trails.json \
    SWITCHBACK_ADDR=0.0.0.0:8080
USER switchback
EXPOSE 8080
ENTRYPOINT ["switchback-api"]

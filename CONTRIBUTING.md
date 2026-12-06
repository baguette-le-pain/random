
# Contributing

Thank you for your interest in contributing to this project.

## Repository Structure

* `mc-plugin/` — Java (Gradle) Paper 1.21.11 plugin
* `bot-server/` — Rust (Axum) service bridging HTTP/2 events to Discord (`serenity`) and Matrix (`matrix-sdk`)

## Getting Started

1. Fork the repository on GitHub.
2. Clone your fork locally:
   ```bash
   git clone https://github.com
   ```
3. Create a new branch for your changes:
   ```bash
   git checkout -b fix-or-feature-name
   ```

## Local Setup & Testing

Run the standard checks inside the directory you modified before submitting a pull request.

### Minecraft Plugin (`mc-plugin/`)
```bash
cd mc-plugin
./gradlew build
```

### Bot Server (`bot-server/`)
Copy the example `.toml` configuration file and provide valid Discord credentials and TLS certificates for local testing. Matrix autogenerates the client.

```bash
cd bot-server
cargo fmt --check
cargo clippy
cargo test
```

## Submitting Changes

1. If your change modifies the JSON payload format or Axum endpoints, make sure both `mc-plugin/` and `bot-server/` are updated together.
2. Do not commit real tokens, `.toml` secrets, or local TLS keys.
3. Commit your changes with clear, descriptive messages, push to your fork, and open a pull request against `main`.



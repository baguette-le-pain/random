#![recursion_limit = "256"]
use crate::api::handle_send_death;
use crate::ctx::{Config, Ctx, MatrixJsonData};
use axum::{Json, Router, extract::State, http::StatusCode, routing::post};
use matrix_sdk::Error;
use matrix_sdk::ruma::events::room::message::RoomMessageEventContent;
use matrix_sdk::ruma::exports::serde_json;
use matrix_sdk::ruma::{OwnedEventId, OwnedRoomId};
use serenity::all::prelude::ClientError::ShardBootFailure;
use std::fs;
use std::sync::Arc;
use tokio::fs::write;
use tokio_util::sync::CancellationToken;

mod api;
mod ctx;
mod text;

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    let toml_content = fs::read_to_string("config.toml")?;
    let static_toml_leaker: &'static str = Box::leak(toml_content.into_boxed_str());
    let config: Config = toml::from_str(&static_toml_leaker)?;
    let matrix_client: Option<matrix_sdk::Client>;
    let matrix_json_data: MatrixJsonData;
    if config.is_matrix {
        let matrix_json_content = std::fs::read_to_string(config.matrix_json_data_path);
        matrix_client = Some(
            matrix_sdk::Client::builder()
                .homeserver_url(config.matrix_homeserver)
                .sqlite_store(config.matrix_sqlite_path, Some(config.matrix_sqlite_key))
                .build()
                .await?,
        );
        let matrix_unwrapped_client = matrix_client.unwrap();
        matrix_json_data = if matrix_json_content.is_ok() {
            let matrix_json_string = matrix_json_content?;
            let json_data: MatrixJsonData = serde_json::from_str(matrix_json_string.as_str())?;
            matrix_unwrapped_client
                .restore_session(json_data.session)
                .await?;
            serde_json::from_str(matrix_json_string.as_str())?
        } else {
            matrix_unwrapped_client
                .matrix_auth()
                .login_username(config.matrix_login_usr, config.matrix_login_passwd)
                .send()
                .await?;
            let json_data: MatrixJsonData = MatrixJsonData {
                session: matrix_unwrapped_client
                    .matrix_auth()
                    .session()
                    .ok_or(ShardBootFailure)?,
                data: flurry::HashMap::new(),
            };
            std::fs::write(
                config.matrix_json_data_path,
                serde_json::to_string(&json_data)?,
            );
            json_data
        }
    }
    let mut discord_client: serenity::Client;
    let cancel = CancellationToken::new();
    let serenity_shard_manager = discord_client.shard_manager.clone();
    let signal_cancel = cancel.clone();
    discord_client.start();
    let ctx: Ctx = Ctx {
        config: config.clone(),
        discord_conn: discord_client.http.clone(),
        matrix_conn: matrix_client.clone(),
        matrix_json_data: matrix_json_data.clone(),
    };
    let axum_router = Router::new()
        .route("send-death", post(handle_send_death))
        .with_state(Arc::new(ctx.clone()));
    let axum_listener = tokio::net::TcpListener::bind(ctx.config.death_api_serve_ip).await?;

    let axum_task = tokio::spawn(async move {
        axum::serve(axum_listener, axum_router).await;
    });
    if ctx.config.is_matrix {
        let matrix_task = tokio::spawn(async move {
            ctx.matrix_conn
                .sync(matrix_sdk::config::SyncSettings::default())
                .await
        });
    }
    if ctx.config.is_discord {
        let serenity_task = tokio::spawn(async move { discord_client.start().await });
    }
    Ok(())
}

use std::sync::Arc;

use matrix_sdk::ruma::{OwnedEventId, OwnedRoomId};

#[derive(serde::Deserialize, Clone)]
pub struct Config<'a> {
    pub mc_server_ip: &'a str,
    pub matrix_room_ids: Vec<&'a str>,
    pub is_matrix: bool,
    pub is_discord: bool,
    pub api_key: &'a str,
    pub plus_minus_equal_range: u32,
    pub matrix_sqlite_key: &'a str,
    pub matrix_sqlite_path: &'a str,
    pub matrix_homeserver: &'a str,
    pub matrix_login_passwd: &'a str,
    pub matrix_login_usr: &'a str,
    pub matrix_json_data_path: &'a str,
    pub death_api_serve_ip: &'a str,
}

#[derive(serde::Deserialize, serde::Serialize, Clone)]
pub struct MatrixJsonData {
    pub session: matrix_sdk::authentication::matrix::MatrixSession,
    pub data: flurry::HashMap<OwnedRoomId, OwnedEventId>,
}

#[derive(Clone)]
pub struct Ctx<'a> {
    pub config: Config<'a>,
    pub discord_conn: Option<Arc<serenity::http::Http>>,
    pub matrix_conn: Option<matrix_sdk::Client>,
    pub matrix_json_data: MatrixJsonData,
}

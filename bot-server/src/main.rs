use axum::{Json, Router, extract::State, http::StatusCode, routing::post};
use dynfmt::{Format, SimpleCurlyFormat};
use matrix_sdk::ruma::events::room::message::RoomMessageEventContent;
use matrix_sdk::ruma::{OwnedEventId, OwnedRoomId};
use std::net::SocketAddr;
use std::{collections::HashMap, default, fs, option};
use subtle::ConstantTimeEq;

use crate::text::{
    AXE_SUFFIX_DATA, BOW_AND_CROSSBOW_SUFFIX_DATA, DRYOUT_DEATH_TEXT, EQUAL_PREFIX_DATA,
    GENERIC_SUFFIX_DATA, MACE_SUFFIX_DATA, MOB_DEATH_TEXT, NOT_WEAPON_PREFIX_DATA,
    OVERKILL_PREFIX_DATA, SELF_ELIMINATION_DEATH_TEXT, SHARP_STICK_SUFFIX_DATA,
    SHOVEL_PICKAXE_AND_HOE_SUFFIX_DATA, SKILLDIFF_PREFIX_DATA, SPLASH_POTION_SUFFIX_DATA,
    SWORD_SUFFIX_DATA,
};
mod text;

#[derive(serde::Deserialize)]
struct Config {
    mc_server_ip: String,
    matrix_room_ids: Vec<String>,
    is_matrix: bool,
    is_discord: bool,
    api_key: String,
    plus_minus_equal_range: u32,
}

#[derive(serde::Deserialize)]
struct NotifierEvent {
    data: HashMap<OwnedRoomId, OwnedEventId>,
}

struct CTX {
    config: Config,
    discord_conn: serenity::Client,
    matrix_conns: Vec<matrix_sdk::Client>,
}

#[derive(serde::Deserialize)]
struct DeathApiStruct {
    api_key: String,
    cause: String,
    victim: String,
    aggressor: String,
    aggressor_equipment_value: u32,
    equipment_value: u32,
    item_name: String,
    item_id: String,
    pvp: bool,
}

fn grab_random_str<'a>(strings: &'a [&'a str]) -> &'a str {
    strings[rand::random_range(0..strings.len())]
}
fn verify_key(provided: &str, expected: &str) -> bool {
    provided.as_bytes().ct_eq(expected.as_bytes()).into()
}
async fn handle_send_death(
    State(ctx): State<CTX>,
    Json(payload): Json<DeathApiStruct>,
) -> StatusCode {
    if !verify_key(payload.api_key.as_str(), ctx.config.api_key.as_str()) {
        return StatusCode::UNAUTHORIZED;
    }
    let roast;
    if !payload.pvp {
        let line = match payload.cause.as_str() {
            c if c.starts_with("mob_") => grab_random_str(MOB_DEATH_TEXT),
            "arrow" | "trident" | "fireball" | "sting" | "spit" | "wind_charge" | "thorns"
            | "indirect_magic" | "explosion" | "sonic_boom" | "wither_skull" | "dragon_breath" => {
                grab_random_str(MOB_DEATH_TEXT)
            }
            "starve" | "wither" | "magic" | "dry_out" => grab_random_str(DRYOUT_DEATH_TEXT),
            c if c.starts_with("generic") => "magically died.",
            _ => grab_random_str(SELF_ELIMINATION_DEATH_TEXT),
        };
        roast = format!("{} {}", payload.victim, line);
    } else {
        let mut is_weapon = true;
        let suffix: &str = match payload.item_id.as_str() {
            id if id.ends_with("_sword") => grab_random_str(SWORD_SUFFIX_DATA),

            id if id.ends_with("_axe") => grab_random_str(AXE_SUFFIX_DATA),

            id if id.ends_with("_shovel") || id.ends_with("_hoe") || id.ends_with("_pickaxe") => {
                is_weapon = false;
                grab_random_str(SHOVEL_PICKAXE_AND_HOE_SUFFIX_DATA)
            }

            id if id.ends_with("_spear") || id == "trident" => {
                grab_random_str(SHARP_STICK_SUFFIX_DATA)
            }

            id if id.ends_with("bow") => grab_random_str(BOW_AND_CROSSBOW_SUFFIX_DATA),

            "mace" => grab_random_str(MACE_SUFFIX_DATA),

            "splash_potion" => grab_random_str(SPLASH_POTION_SUFFIX_DATA),

            _ => {
                is_weapon = false;
                grab_random_str(GENERIC_SUFFIX_DATA)
            }
        };
        let prefix;
        if is_weapon {
            if (payload
                .equipment_value
                .saturating_sub(ctx.config.plus_minus_equal_range)
                ..=payload.equipment_value + ctx.config.plus_minus_equal_range)
                .contains(&payload.aggressor_equipment_value)
            {
                prefix = grab_random_str(EQUAL_PREFIX_DATA);
            } else if payload.equipment_value < payload.aggressor_equipment_value {
                prefix = grab_random_str(OVERKILL_PREFIX_DATA);
            } else {
                prefix = grab_random_str(SKILLDIFF_PREFIX_DATA);
            }
        } else {
            prefix = grab_random_str(NOT_WEAPON_PREFIX_DATA);
        }
        roast = format!(
            "{} {} {} who {} with a {}",
            payload.aggressor, prefix, payload.victim, suffix, payload.item_name
        );
    }
    let content = RoomMessageEventContent::text_plain(&roast);
    for i in 0..ctx.matrix_conns.len() {
        let rooms = ctx.matrix_conns[i].joined_rooms();
        for x in 0..rooms.len() {
            rooms[x].send(content.clone());
        }
    }

    StatusCode::OK
}

#[tokio::main]
async fn main() -> Result<(), Box<dyn std::error::Error>> {
    let toml_content = fs::read_to_string("config.toml")?;
    let config: Config = toml::from_str(&toml_content)?;
    loop {
        let axum_router = Router::new().route("send-death", post(handle_send_death));
    }
}

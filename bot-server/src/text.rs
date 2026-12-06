pub const MOB_DEATH_TEXT: &[&str] = &[]; //died to a mob/boss
pub const DRYOUT_DEATH_TEXT: &[&str] = &[]; //died due to wither hunger ect
pub const SELF_ELIMINATION_DEATH_TEXT: &[&str] = &[]; // jumped off a cliff into lava ect
pub const OVERKILL_PREFIX_DATA: &[&str] = &[]; // steamrolled in terms of equipment
pub const EQUAL_PREFIX_DATA: &[&str] = &[]; //equal in equipment
pub const SKILLDIFF_PREFIX_DATA: &[&str] = &[]; //aggressor has worse equipment
pub const NOT_WEAPON_PREFIX_DATA: &[&str] = &[]; //killed without a weapon
pub const GENERIC_SUFFIX_DATA: &[&str] = &["was killed", "was murdered"]; // generic suffix data for stuff not in list below
pub const AXE_SUFFIX_DATA: &[&str] = &["was beheaded", "was executed"]; // axe kill
pub const SWORD_SUFFIX_DATA: &[&str] = &["was butchered like a pig", "was quartered"]; // sword kill
pub const SHOVEL_PICKAXE_AND_HOE_SUFFIX_DATA: &[&str] =
    &["had their head bashed in", "was beat to death"]; // shovel pickaxe and hoe kill
pub const SHARP_STICK_SUFFIX_DATA: &[&str] = &["was turned into a kebab", "was run through"]; // kills with spears/tridents
pub const BOW_AND_CROSSBOW_SUFFIX_DATA: &[&str] = &[
    "was shot like a fish in a barrel",
    "was shot like a medival knight",
]; // bow/crossbow kill
pub const MACE_SUFFIX_DATA: &[&str] = &[]; //mace kill
pub const SPLASH_POTION_SUFFIX_DATA: &[&str] = &[]; // pot kill

// suffix and prefix data is stiched together like this "{victim} {prefix} who {suffix} with {weapon}"

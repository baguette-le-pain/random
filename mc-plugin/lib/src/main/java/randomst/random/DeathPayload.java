package randomst.random;

import com.google.gson.JsonObject;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

// Builds the JSON body sent for a player death. Kept separate from the plugin so it can be
// tested without a running server.
final class DeathPayload {

    private final String apiKey;
    private final Map<Material, Long> itemValues;

    DeathPayload(String apiKey, Map<Material, Long> itemValues) {
        this.apiKey = apiKey;
        this.itemValues = itemValues;
    }

    // Adds "https://" when the URL has no scheme. Throws IllegalArgumentException if invalid.
    static URI parseEndpoint(String url) {
        if (!url.contains("://")) {
            url = "https://" + url;
        }
        return URI.create(url);
    }

    static Map<Material, Long> parseItemValues(List<Map<?, ?>> entries, Logger logger) {
        Map<Material, Long> values = new HashMap<>();
        for (Map<?, ?> entry : entries) {
            Object item = entry.get("item");
            Material material = item == null ? null : Material.matchMaterial(item.toString());
            if (material == null) {
                logger.warning("Unknown item in itemValues: " + item);
                continue;
            }
            Object value = entry.get("value");
            if (!(value instanceof Integer || value instanceof Long) || ((Number) value).longValue() < 0) {
                logger.warning("Value for " + item + " in itemValues must be a non-negative whole number");
                continue;
            }
            values.put(material, ((Number) value).longValue());
        }
        return values;
    }

    // cause is the damage type key, e.g. "player_attack".
    JsonObject build(Player victim, String cause, DamageSource source) {
        JsonObject body = new JsonObject();
        body.addProperty("api_key", apiKey);
        body.addProperty("cause", cause);
        body.addProperty("victim", victim.getName());
        body.addProperty("equipment_value", equipmentValue(victim));

        // Every field is always present (blank when unknown) so the receiver can deserialize
        // into a fixed struct.
        String aggressor = "";
        long aggressorEquipmentValue = 0;
        String itemName = "";
        String itemId = "";
        Entity attacker = findAttacker(victim, source);
        if (attacker != null) {
            aggressor = entityName(attacker);
            if (attacker instanceof LivingEntity living) {
                aggressorEquipmentValue = equipmentValue(living);
            }
            ItemStack weapon = heldItem(attacker);
            if (weapon != null) {
                itemName = itemName(weapon);
                itemId = weapon.getType().getKey().getKey();
            }
        } else {
            String block = findBlockAggressor(victim);
            if (block != null) {
                aggressor = block;
            }
        }
        body.addProperty("pvp", attacker instanceof Player && attacker != victim);
        body.addProperty("aggressor", aggressor);
        body.addProperty("aggressor_equipment_value", aggressorEquipmentValue);
        body.addProperty("item_name", itemName);
        body.addProperty("item_id", itemId);
        return body;
    }

    // Sum of the configured values of an entity's armor and held items.
    long equipmentValue(LivingEntity entity) {
        EntityEquipment equipment = entity.getEquipment();
        if (equipment == null) {
            return 0;
        }
        long total = 0;
        for (ItemStack item : equipment.getArmorContents()) {
            total += itemValue(item);
        }
        total += itemValue(equipment.getItemInMainHand());
        total += itemValue(equipment.getItemInOffHand());
        return total;
    }

    private long itemValue(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return 0;
        }
        return itemValues.getOrDefault(item.getType(), 0L) * item.getAmount();
    }

    // The entity responsible for the death: the shooter of a projectile, the direct attacker,
    // or whoever last hit the victim (e.g. knocked them into lava).
    static Entity findAttacker(Player victim, DamageSource source) {
        Entity causing = source.getCausingEntity();
        if (causing != null && causing != victim) {
            return causing;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            return shooter;
        }
        if (direct != null && direct != victim) {
            return direct;
        }
        EntityDamageEvent last = victim.getLastDamageCause();
        if (last instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (damager instanceof Projectile projectile) {
                ProjectileSource shooter = projectile.getShooter();
                if (shooter instanceof Entity shooterEntity) {
                    return shooterEntity;
                }
            }
            if (damager != victim) {
                return damager;
            }
        }
        return victim.getKiller();
    }

    private static String findBlockAggressor(Player victim) {
        if (victim.getLastDamageCause() instanceof EntityDamageByBlockEvent byBlock) {
            Block block = byBlock.getDamager();
            if (block != null) {
                return block.getType().getKey().getKey();
            }
        }
        return null;
    }

    private static ItemStack heldItem(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return null;
        }
        EntityEquipment equipment = living.getEquipment();
        if (equipment == null) {
            return null;
        }
        ItemStack item = equipment.getItemInMainHand();
        if (item.getType() == Material.AIR || item.isEmpty()) {
            return null;
        }
        return item;
    }

    private static String itemName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return PlainTextComponentSerializer.plainText().serialize(item.getItemMeta().displayName());
        }
        return prettify(item.getType().getKey().getKey());
    }

    private static String entityName(Entity entity) {
        if (entity instanceof Player player) {
            return player.getName();
        }
        if (entity.customName() != null) {
            return PlainTextComponentSerializer.plainText().serialize(entity.customName());
        }
        return entity.getType().getKey().getKey();
    }

    // "diamond_sword" -> "Diamond Sword"
    static String prettify(String key) {
        StringBuilder out = new StringBuilder();
        for (String word : key.split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.toString();
    }
}

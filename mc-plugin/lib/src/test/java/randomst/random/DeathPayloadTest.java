package randomst.random;

import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DeathPayloadTest {

    private static final Map<Material, Long> VALUES = Map.of(
            Material.DIAMOND_SWORD, 10L,
            Material.DIAMOND_HELMET, 5L,
            Material.DIAMOND_CHESTPLATE, 8L,
            Material.ARROW, 1L);

    private final DeathPayload payload = new DeathPayload("secret", VALUES);

    // --- build ---

    @Test
    void pvpKillWithSword() {
        Player victim = player("Alice", equipment(item(Material.DIAMOND_CHESTPLATE), null, null));
        Player killer = player("Bob", equipment(item(Material.DIAMOND_HELMET), item(Material.DIAMOND_SWORD), null));

        JsonObject body = payload.build(victim, "player_attack", source(killer, killer));

        assertEquals("secret", body.get("api_key").getAsString());
        assertEquals("player_attack", body.get("cause").getAsString());
        assertEquals("Alice", body.get("victim").getAsString());
        assertEquals(8, body.get("equipment_value").getAsLong());
        assertTrue(body.get("pvp").getAsBoolean());
        assertEquals("Bob", body.get("aggressor").getAsString());
        assertEquals(15, body.get("aggressor_equipment_value").getAsLong());
        assertEquals("Diamond Sword", body.get("item_name").getAsString());
        assertEquals("diamond_sword", body.get("item_id").getAsString());
    }

    @Test
    void customWeaponNameIsUsed() {
        Player victim = player("Alice", null);
        ItemStack sword = item(Material.DIAMOND_SWORD);
        ItemMeta meta = mock(ItemMeta.class);
        when(meta.hasDisplayName()).thenReturn(true);
        when(meta.displayName()).thenReturn(Component.text("Excalibur"));
        when(sword.hasItemMeta()).thenReturn(true);
        when(sword.getItemMeta()).thenReturn(meta);
        Player killer = player("Bob", equipment(null, sword, null));

        JsonObject body = payload.build(victim, "player_attack", source(killer, killer));

        assertEquals("Excalibur", body.get("item_name").getAsString());
        assertEquals("diamond_sword", body.get("item_id").getAsString());
    }

    @Test
    void projectileIsAttributedToShooter() {
        Player victim = player("Alice", null);
        Skeleton skeleton = mob(Skeleton.class, EntityType.SKELETON, equipment(null, item(Material.BOW), null));
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(skeleton);

        JsonObject body = payload.build(victim, "arrow", source(null, arrow));

        assertFalse(body.get("pvp").getAsBoolean());
        assertEquals("skeleton", body.get("aggressor").getAsString());
        assertEquals("Bow", body.get("item_name").getAsString());
        assertEquals("bow", body.get("item_id").getAsString());
    }

    @Test
    void customMobNameIsUsed() {
        Player victim = player("Alice", null);
        Zombie zombie = mob(Zombie.class, EntityType.ZOMBIE, null);
        when(zombie.customName()).thenReturn(Component.text("Gary"));

        JsonObject body = payload.build(victim, "mob_attack", source(zombie, zombie));

        assertEquals("Gary", body.get("aggressor").getAsString());
        assertEquals("", body.get("item_name").getAsString());
        assertEquals("", body.get("item_id").getAsString());
    }

    @Test
    void emptyHandMeansNoWeapon() {
        Player victim = player("Alice", null);
        ItemStack air = item(Material.AIR);
        when(air.isEmpty()).thenReturn(true);
        Player killer = player("Bob", equipment(null, air, null));

        JsonObject body = payload.build(victim, "player_attack", source(killer, killer));

        assertEquals("Bob", body.get("aggressor").getAsString());
        assertEquals("", body.get("item_name").getAsString());
        assertEquals("", body.get("item_id").getAsString());
    }

    @Test
    void blockDeathReportsBlockAsAggressor() {
        Player victim = player("Alice", null);
        Block cactus = mock(Block.class);
        when(cactus.getType()).thenReturn(Material.CACTUS);
        EntityDamageByBlockEvent last = mock(EntityDamageByBlockEvent.class);
        when(last.getDamager()).thenReturn(cactus);
        when(victim.getLastDamageCause()).thenReturn(last);

        JsonObject body = payload.build(victim, "cactus", source(null, null));

        assertFalse(body.get("pvp").getAsBoolean());
        assertEquals("cactus", body.get("aggressor").getAsString());
        assertEquals(0, body.get("aggressor_equipment_value").getAsLong());
        assertEquals("", body.get("item_name").getAsString());
    }

    @Test
    void environmentalDeathHasAllFieldsBlank() {
        Player victim = player("Alice", null);

        JsonObject body = payload.build(victim, "fall", source(null, null));

        assertEquals(Set.of("api_key", "cause", "victim", "equipment_value", "pvp", "aggressor",
                "aggressor_equipment_value", "item_name", "item_id"), body.keySet());
        assertEquals("fall", body.get("cause").getAsString());
        assertFalse(body.get("pvp").getAsBoolean());
        assertEquals("", body.get("aggressor").getAsString());
        assertEquals(0, body.get("aggressor_equipment_value").getAsLong());
        assertEquals("", body.get("item_name").getAsString());
        assertEquals("", body.get("item_id").getAsString());
    }

    @Test
    void selfInflictedDamageIsNotPvp() {
        Player victim = player("Alice", null);

        JsonObject body = payload.build(victim, "explosion", source(victim, victim));

        assertFalse(body.get("pvp").getAsBoolean());
        assertEquals("", body.get("aggressor").getAsString());
    }

    // --- findAttacker ---

    @Test
    void attackerFallsBackToLastDamager() {
        Player victim = player("Alice", null);
        Player pusher = player("Bob", null);
        EntityDamageByEntityEvent last = mock(EntityDamageByEntityEvent.class);
        when(last.getDamager()).thenReturn(pusher);
        when(victim.getLastDamageCause()).thenReturn(last);

        assertSame(pusher, DeathPayload.findAttacker(victim, source(null, null)));
    }

    @Test
    void attackerFallsBackToShooterOfLastProjectile() {
        Player victim = player("Alice", null);
        Player archer = player("Bob", null);
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(archer);
        EntityDamageByEntityEvent last = mock(EntityDamageByEntityEvent.class);
        when(last.getDamager()).thenReturn(arrow);
        when(victim.getLastDamageCause()).thenReturn(last);

        assertSame(archer, DeathPayload.findAttacker(victim, source(null, null)));
    }

    @Test
    void attackerFallsBackToKiller() {
        Player victim = player("Alice", null);
        Player killer = player("Bob", null);
        when(victim.getKiller()).thenReturn(killer);

        assertSame(killer, DeathPayload.findAttacker(victim, source(null, null)));
    }

    @Test
    void noAttackerWhenNothingHitVictim() {
        Player victim = player("Alice", null);

        assertNull(DeathPayload.findAttacker(victim, source(null, null)));
    }

    // --- equipmentValue ---

    @Test
    void equipmentValueMultipliesByStackSize() {
        ItemStack arrows = item(Material.ARROW);
        when(arrows.getAmount()).thenReturn(64);
        Player p = player("Alice", equipment(item(Material.DIAMOND_HELMET), item(Material.DIAMOND_SWORD), arrows));

        assertEquals(5 + 10 + 64, payload.equipmentValue(p));
    }

    @Test
    void unlistedAndEmptyItemsAreWorthNothing() {
        ItemStack empty = item(Material.DIAMOND_SWORD);
        when(empty.isEmpty()).thenReturn(true);
        Player p = player("Alice", equipment(item(Material.DIRT), empty, null));

        assertEquals(0, payload.equipmentValue(p));
    }

    @Test
    void missingEquipmentIsWorthNothing() {
        assertEquals(0, payload.equipmentValue(player("Alice", null)));
    }

    // --- parseItemValues ---

    @Test
    void parsesValidItemValues() {
        List<String> warnings = new ArrayList<>();
        Map<Material, Long> values = DeathPayload.parseItemValues(List.of(
                Map.of("item", "diamond_sword", "value", 10),
                Map.of("item", "minecraft:diamond_boots", "value", 4L),
                Map.of("item", "DIRT", "value", 0)), logger(warnings));

        assertEquals(Map.of(Material.DIAMOND_SWORD, 10L, Material.DIAMOND_BOOTS, 4L, Material.DIRT, 0L), values);
        assertEquals(List.of(), warnings);
    }

    @Test
    void skipsInvalidItemValues() {
        List<String> warnings = new ArrayList<>();
        Map<Material, Long> values = DeathPayload.parseItemValues(List.of(
                Map.of("item", "not_a_real_item", "value", 1),
                Map.of("value", 1),
                Map.of("item", "diamond_sword", "value", -1),
                Map.of("item", "diamond_helmet", "value", 2.5),
                Map.of("item", "diamond_boots", "value", "3"),
                Map.of("item", "diamond_leggings")), logger(warnings));

        assertEquals(Map.of(), values);
        assertEquals(6, warnings.size());
        assertTrue(warnings.get(0).contains("Unknown item"));
        assertTrue(warnings.get(2).contains("non-negative whole number"));
    }

    // --- parseEndpoint / prettify ---

    @Test
    void endpointDefaultsToHttps() {
        assertEquals(URI.create("https://example.com/send-death/"), DeathPayload.parseEndpoint("example.com/send-death/"));
    }

    @Test
    void endpointKeepsExplicitScheme() {
        assertEquals(URI.create("http://localhost:8080/x"), DeathPayload.parseEndpoint("http://localhost:8080/x"));
    }

    @Test
    void invalidEndpointThrows() {
        assertThrows(IllegalArgumentException.class, () -> DeathPayload.parseEndpoint("exa mple.com"));
    }

    @Test
    void prettifiesKeys() {
        assertEquals("Diamond Sword", DeathPayload.prettify("diamond_sword"));
        assertEquals("Bow", DeathPayload.prettify("bow"));
        assertEquals("A B", DeathPayload.prettify("_a__b_"));
        assertEquals("", DeathPayload.prettify(""));
    }

    // --- helpers ---

    private static Player player(String name, EntityEquipment equipment) {
        Player p = mock(Player.class);
        when(p.getName()).thenReturn(name);
        when(p.getType()).thenReturn(EntityType.PLAYER);
        when(p.getEquipment()).thenReturn(equipment);
        return p;
    }

    private static <T extends LivingEntity> T mob(Class<T> type, EntityType entityType, EntityEquipment equipment) {
        T mob = mock(type);
        when(mob.getType()).thenReturn(entityType);
        when(mob.getEquipment()).thenReturn(equipment);
        return mob;
    }

    private static ItemStack item(Material material) {
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(material);
        when(item.getAmount()).thenReturn(1);
        return item;
    }

    private static EntityEquipment equipment(ItemStack helmet, ItemStack mainHand, ItemStack offHand) {
        ItemStack empty = item(Material.AIR);
        when(empty.isEmpty()).thenReturn(true);
        EntityEquipment equipment = mock(EntityEquipment.class);
        when(equipment.getArmorContents()).thenReturn(new ItemStack[]{null, null, null, helmet});
        when(equipment.getItemInMainHand()).thenReturn(mainHand != null ? mainHand : empty);
        when(equipment.getItemInOffHand()).thenReturn(offHand != null ? offHand : empty);
        return equipment;
    }

    private static DamageSource source(Entity causing, Entity direct) {
        DamageSource source = mock(DamageSource.class);
        when(source.getCausingEntity()).thenReturn(causing);
        when(source.getDirectEntity()).thenReturn(direct);
        return source;
    }

    private static Logger logger(List<String> warnings) {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override public void publish(LogRecord record) { warnings.add(record.getMessage()); }
            @Override public void flush() {}
            @Override public void close() {}
        });
        return logger;
    }
}

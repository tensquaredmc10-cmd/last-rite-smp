package com.tensquared.lastrite;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

public final class Registry {
    public static final DataComponentType<Identity> IDENTITY = net.minecraft.core.Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, LastRite.id("identity"),
            DataComponentType.<Identity>builder().persistent(Identity.CODEC).networkSynchronized(Identity.STREAM).ignoreSwapAnimation().build());
    /** Present while Mjolnir is in the air. The hand then shows nothing. */
    public static final DataComponentType<Boolean> THROWN = net.minecraft.core.Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, LastRite.id("thrown"),
            DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).ignoreSwapAnimation().build());

    private static final Map<MythicType, Item> ITEMS = new EnumMap<>(MythicType.class);
    public static Item PLANET;
    public static final EntityType<PropEntity> PROP = entity("prop", EntityType.Builder.<PropEntity>of(PropEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().noSummon().fireImmune().clientTrackingRange(32).updateInterval(1));
    public static final EntityType<FxEntity> FX = entity("fx", EntityType.Builder.<FxEntity>of(FxEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().noSummon().fireImmune().clientTrackingRange(32).updateInterval(1));
    public static final EntityType<CloneEntity> CLONE = entity("clone", EntityType.Builder.<CloneEntity>of(CloneEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).noSave().noSummon().fireImmune().clientTrackingRange(10).updateInterval(2));

    private Registry() {}

    private static <T extends net.minecraft.world.entity.Entity> EntityType<T> entity(String name, EntityType.Builder<T> b) {
        ResourceKey<EntityType<?>> k = ResourceKey.create(Registries.ENTITY_TYPE, LastRite.id(name));
        return net.minecraft.core.Registry.register(BuiltInRegistries.ENTITY_TYPE, k, b.build(k));
    }

    public static Item item(MythicType t) { return ITEMS.get(t); }

    /** A picture of the weapon. It has no identity, so it is worth nothing outside a display. */
    public static ItemStack picture(MythicType t) { return new ItemStack(item(t)); }

    public static void init() {
        for (MythicType t : MythicType.values()) {
            Identifier id = LastRite.id(t.path());
            Item.Properties p = like(t.base(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.EPIC));
            Item item = switch (t) {
                case VOID_FALL -> new MaceWeapon(t, p);
                case IGNIS -> new BowWeapon(t, p);
                case WAR_LORD -> new AxeWeapon(t, p);
                default -> new PlainWeapon(t, p);
            };
            ITEMS.put(t, net.minecraft.core.Registry.register(BuiltInRegistries.ITEM, id, item));
        }
        Identifier planet = LastRite.id("doomsday_planet");
        PLANET = net.minecraft.core.Registry.register(BuiltInRegistries.ITEM, planet, new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, planet)).stacksTo(1)));
        FabricDefaultAttributeRegistry.register(CLONE, CloneEntity.attributes());
    }

    /** Copies how the vanilla weapon behaves, except that lava and fire can destroy it. */
    @SuppressWarnings("unchecked")
    private static Item.Properties like(Item base, Item.Properties p) {
        for (TypedDataComponent<?> c : base.components()) {
            DataComponentType<?> t = c.type();
            if (t == DataComponents.ITEM_NAME || t == DataComponents.ITEM_MODEL || t == DataComponents.DAMAGE_RESISTANT || t == DataComponents.RARITY) continue;
            p.component((DataComponentType<Object>) t, c.value());
        }
        return p;
    }

    private static void tooltip(MythicType t, Consumer<Component> out) {
        out.accept(Txt.of("Mythic. Only one exists.", Txt.GOLD));
        out.accept(Txt.of(t.passive, Txt.GRAY));
        for (Ability a : t.abilities()) out.accept(Txt.of(a.display, t.color).append(Txt.of("  " + a.description, Txt.DARK)));
        out.accept(Txt.of("Void, lava, fire and wear destroy it forever.", Txt.RED));
    }

    public static final class PlainWeapon extends Item implements Mythic {
        private final MythicType type;
        PlainWeapon(MythicType t, Properties p) { super(p); type = t; }
        @Override public MythicType mythicType() { return type; }
        @Override public Component getName(ItemStack s) { return Txt.name(type); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) { tooltip(type, out); }
    }

    public static final class MaceWeapon extends MaceItem implements Mythic {
        private final MythicType type;
        MaceWeapon(MythicType t, Properties p) { super(p); type = t; }
        @Override public MythicType mythicType() { return type; }
        @Override public Component getName(ItemStack s) { return Txt.name(type); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) { tooltip(type, out); }
    }

    public static final class AxeWeapon extends AxeItem implements Mythic {
        private final MythicType type;
        AxeWeapon(MythicType t, Properties p) { super(ToolMaterial.NETHERITE, 5, -3, p); type = t; }
        @Override public MythicType mythicType() { return type; }
        @Override public Component getName(ItemStack s) { return Txt.name(type); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) { tooltip(type, out); }
    }

    public static final class BowWeapon extends BowItem implements Mythic {
        private final MythicType type;
        BowWeapon(MythicType t, Properties p) { super(p); type = t; }
        @Override public MythicType mythicType() { return type; }
        @Override public Component getName(ItemStack s) { return Txt.name(type); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) { tooltip(type, out); }

        @Override protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean crit) {
            Projectile p = super.createProjectile(level, shooter, weapon, ammo, crit);
            if (shooter instanceof net.minecraft.server.level.ServerPlayer sp) Ignis.prepare(sp, p, weapon);
            return p;
        }

        @Override protected void shootProjectile(LivingEntity shooter, Projectile p, int i, float speed, float spread, float angle, LivingEntity target) {
            super.shootProjectile(shooter, p, i, speed, spread, angle, target);
            Ignis.launched(p);
        }
    }
}

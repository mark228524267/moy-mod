package com.arcanum.magic;

import com.arcanum.Arcanum;
import com.arcanum.StaffItem;
import com.arcanum.mob.MineMob;
import com.arcanum.net.CutscenePayload;
import com.arcanum.net.SyncPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;

/** Вся серверная логика магии: касты, прокачка, мана, характеристики, очки за убийства, катсцены. */
public final class MagicManager {
	/** Через сколько тиков после старта катсцены срабатывает заклинание. */
	public static final int CUTSCENE_CAST_AT = 62;
	/** Количество слотов заклинаний. */
	public static final int SLOTS = 4;
	/** Полная длительность катсцены (должна совпадать с клиентом). */
	public static final int CUTSCENE_LEN = 92;

	public static void init() {
		Spells.init();
		Skills.init();

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			PlayerMagic m = data(handler.player);
			if (!m.gotKit) {
				m.gotKit = true;
				handler.player.giveItemStack(new ItemStack(com.arcanum.ModItems.CONTINENT_MAP));
				handler.player.giveItemStack(new ItemStack(com.arcanum.ModItems.STAFFS[0]));
				markDirty(handler.player);
			}
			// открыть все рецепты мода в зелёной книге (придёт уведомление «новые рецепты»)
			java.util.List<net.minecraft.recipe.RecipeEntry<?>> mine = new java.util.ArrayList<>();
			for (net.minecraft.recipe.RecipeEntry<?> re : server.getRecipeManager().values()) {
				if (re.id().getNamespace().equals(Arcanum.ID)) mine.add(re);
			}
			handler.player.unlockRecipes(mine);
			sync(handler.player);
		});

		ServerTickEvents.END_SERVER_TICK.register(MagicManager::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> Levels.tagOnLoad(entity));

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(source.getAttacker() instanceof ServerPlayerEntity sp)) return;
			if (!(entity instanceof MobEntity mob)) return;
			PlayerMagic m = data(sp);
			double mult = 1 + 0.1 * m.level("wisdom");
			if (mob instanceof MineMob) mult *= 2;
			int gain = Math.max(1, (int) Math.ceil(mob.getMaxHealth() / 6.0 * mult));
			m.points += gain;
			m.gold += Math.max(1, Math.round(mob.getMaxHealth() / 4));
			Quests.onKill(sp, m, entity);
			markDirty(sp);
			int vl = Levels.of(entity), xp = Levels.xpFor(vl, sp.experienceLevel, mult);
			sp.addExperience(xp);
			sp.sendMessage(Text.literal("Ур. " + vl + ": +" + xp + " опыта, +" + gain + " очк. прокачки").formatted(Formatting.GOLD), true);
			sync(sp);
		});
	}

	// ---------- данные ----------
	public static PlayerMagic data(ServerPlayerEntity p) {
		MinecraftServer server = p.getServer();
		PlayerMagic m = MagicState.get(server).players.computeIfAbsent(p.getUuid(), k -> new PlayerMagic());
		if (m.mana < 0) m.mana = maxMana(m);
		return m;
	}

	public static void markDirty(ServerPlayerEntity p) {
		MagicState.get(p.getServer()).markDirty();
	}

	public static int maxMana(PlayerMagic m) { return 50 + 20 * m.level("mana"); }

	/** Максимум маны с учётом посоха в руке (+8 за единицу мощности). */
	public static int maxMana(ServerPlayerEntity p, PlayerMagic m) { return maxMana(m) + 8 * StaffItem.power(findStaff(p)); }

	public static void addMana(ServerPlayerEntity p, int n) {
		PlayerMagic m = data(p);
		m.mana = Math.min(maxMana(p, m), m.mana + n);
		sync(p);
	}

	public static void addGold(ServerPlayerEntity p, int n) {
		PlayerMagic m = data(p);
		m.gold = Math.max(0, m.gold + n);
		markDirty(p);
		sync(p);
	}

	public static ItemStack findStaff(ServerPlayerEntity p) {
		if (p.getMainHandStack().getItem() instanceof StaffItem) return p.getMainHandStack();
		if (p.getOffHandStack().getItem() instanceof StaffItem) return p.getOffHandStack();
		return ItemStack.EMPTY;
	}

	private static void msg(ServerPlayerEntity p, String s) {
		p.sendMessage(Text.literal(s).formatted(Formatting.RED), true);
	}

	// ---------- тик ----------
	private static void tick(MinecraftServer server) {
		int t = server.getTicks();
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			PlayerMagic m = data(p);
			double max = maxMana(p, m);
			double regen = (2.0 + 0.6 * m.level("focus") + 0.4 * StaffItem.power(findStaff(p))) / 20.0;
			if (m.mana < max) m.mana = Math.min(max, m.mana + regen);
			if (t % 10 == 0) {
				applyStats(p, m);
				sync(p);
			}
		}
	}

	private static void applyStats(ServerPlayerEntity p, PlayerMagic m) {
		mod(p, EntityAttributes.GENERIC_MAX_HEALTH, "vitality", 2.0 * m.level("vitality"), EntityAttributeModifier.Operation.ADD_VALUE);
		mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, "strength", 0.5 * m.level("strength"), EntityAttributeModifier.Operation.ADD_VALUE);
		mod(p, EntityAttributes.GENERIC_ARMOR, "toughness", 1.0 * m.level("armor"), EntityAttributeModifier.Operation.ADD_VALUE);
		mod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, "agility", 0.03 * m.level("agility"), EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		boolean sword = p.getMainHandStack().getItem() instanceof SwordItem;
		mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, "sword", sword ? 0.07 * m.level("sword") : 0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		mod(p, EntityAttributes.GENERIC_ATTACK_SPEED, "sword_speed", sword ? 0.02 * m.level("sword") : 0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
	}

	private static void mod(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, String name, double v,
							EntityAttributeModifier.Operation op) {
		EntityAttributeInstance inst = p.getAttributeInstance(attr);
		if (inst == null) return;
		Identifier id = Arcanum.id(name);
		EntityAttributeModifier cur = inst.getModifier(id);
		if (v == 0) {
			if (cur != null) inst.removeModifier(id);
			return;
		}
		if (cur != null && Math.abs(cur.value() - v) < 1.0E-9) return;
		inst.overwritePersistentModifier(new EntityAttributeModifier(id, v, op));
	}

	// ---------- синхронизация ----------
	public static void sync(ServerPlayerEntity p) {
		PlayerMagic m = data(p);
		long now = p.getServerWorld().getTime();
		int[] cd = new int[SLOTS];
		for (int i = 0; i < SLOTS; i++) {
			Long until = m.slots[i].isEmpty() ? null : m.cd.get(m.slots[i]);
			cd[i] = until == null ? 0 : (int) Math.max(0, until - now);
		}
		ServerPlayNetworking.send(p, new SyncPayload(p.isCreative() ? 99999 : m.points, (int) m.mana, maxMana(p, m), m.gold, com.arcanum.magic.Quests.describe(m),
				new LinkedHashMap<>(m.lvl), m.slots.clone(), cd));
	}

	// ---------- прокачка ----------
	public static void learn(ServerPlayerEntity p, String id) {
		Skill s = Skills.BY_ID.get(id);
		if (s == null) return;
		PlayerMagic m = data(p);
		int cur = m.level(id);
		if (cur >= s.max()) { msg(p, "Максимальный уровень"); return; }
		if (s.parent() != null && m.level(s.parent()) < 1) { msg(p, "Сначала изучите предыдущий навык ветки"); return; }
		if (s.group().equals(School.LIGHTNING.name()) && !Skills.lightningOpen(m::level)) {
			msg(p, "Электричество откроется, когда мастерство другой школы достигнет 5 уровня");
			return;
		}
		if (s.group().equals(School.CIRCLE.name()) && !Skills.circleOpen(m::level)) {
			msg(p, "Магия кругов откроется, когда вы полностью изучите (все 50 заклинаний) одну из школ");
			return;
		}
		boolean cr = p.isCreative();
		int price = cr ? 0 : s.priceFor(cur);
		if (m.points < price) { msg(p, "Нужно очков: " + price); return; }
		m.points -= price;
		m.lvl.put(id, cur + 1);
		if (s.spell() != null && cur == 0) {
			for (int i = 0; i < SLOTS; i++) {
				if (m.slots[i].isEmpty()) { m.slots[i] = id; break; }
			}
		}
		markDirty(p);
		applyStats(p, m);
		p.sendMessage(Text.literal(s.name() + " — уровень " + (cur + 1)).formatted(Formatting.GREEN), true);
		sync(p);
	}

	public static void bind(ServerPlayerEntity p, String id, int slot) {
		if (slot < 0 || slot >= SLOTS) return;
		PlayerMagic m = data(p);
		if (id.isEmpty()) {
			m.slots[slot] = "";
		} else {
			Spell sp = Spells.BY_ID.get(id);
			if (sp == null || m.level(id) < 1) return;
			for (int i = 0; i < SLOTS; i++) if (m.slots[i].equals(id)) m.slots[i] = "";
			m.slots[slot] = id;
		}
		markDirty(p);
		sync(p);
	}

	// ---------- касты ----------
	public static void cast(ServerPlayerEntity p, int slot) {
		if (slot < 0 || slot >= SLOTS) return;
		PlayerMagic m = data(p);
		long now = p.getServerWorld().getTime();
		if (now < m.busyUntil) return;
		String id = m.slots[slot];
		if (id.isEmpty()) { msg(p, "Слот " + (slot + 1) + " пуст — привяжите заклинание в меню (R)"); return; }
		Spell sp = Spells.BY_ID.get(id);
		int skill = m.level(id);
		if (sp == null || skill < 1) { msg(p, "Заклинание не изучено"); return; }
		Long until = m.cd.get(id);
		if (until != null && until > now) {
			msg(p, "Перезарядка: " + String.format("%.1f", (until - now) / 20.0) + " с");
			return;
		}
		ItemStack staff = findStaff(p);
		int cap = staff.isEmpty() ? 1 : StaffItem.levelCap(staff);
		int lvl = Math.min(skill, cap);
		double cost = sp.mana() * (1 + 0.28 * (lvl - 1));
		if (m.mana < cost && !p.isCreative()) { msg(p, "Недостаточно маны (" + (int) cost + ")"); return; }
		boolean circle = sp.school() == School.CIRCLE && !p.isCreative();
		if (circle && !takeScroll(p, false)) { msg(p, "Нужен начертанный круг: нарисуйте его на столе мага (бумага + чернильный мешок)"); return; }
		if (!p.isCreative()) m.mana -= cost;
		if (circle) takeScroll(p, true);
		double cdMul = Math.max(0.3, 1 - 0.04 * m.level("haste")) * (1 - 0.05 * (lvl - 1));
		m.cd.put(id, now + (long) (sp.cooldown() * cdMul));

		Ctx c = new Ctx(p, p.getServerWorld(), lvl, StaffItem.power(staff), 1 + 0.08 * m.level(sp.school().masteryId()));
		if (m.seen.add(id)) {
			// Первый каст: катсцена, защита игрока и каст в кульминации.
			markDirty(p);
			m.busyUntil = now + CUTSCENE_LEN;
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, CUTSCENE_LEN + 20, 4, false, false, false));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, CUTSCENE_LEN, 7, false, false, false));
			ServerPlayNetworking.send(p, new CutscenePayload(id));
			Tasks.later(CUTSCENE_CAST_AT, () -> {
				if (c.live()) run(c, sp);
			});
		} else {
			run(c, sp);
		}
		sync(p);
	}

	private static void run(Ctx c, Spell sp) {
		Fx.sound(c.w, c.p.getPos(), sp.school().sound(), 0.9f, 1.0f);
		flourish(c, sp);
		try {
			sp.fn().cast(c);
		} catch (Throwable t) {
			t.printStackTrace();
		}
	}

	/** Общая визуализация любого каста: три светящихся круга-«врата» перед руками, большой круг на земле и искры. */
	private static void flourish(Ctx c, Spell sp) {
		net.minecraft.particle.ParticleEffect main = sp.school().particle();
		int rgb = sp.school().color;
		net.minecraft.util.math.Vec3d o = c.p.getPos(), look = Fx.look(c), eye = c.p.getEyePos();
		Fx.particles(c.w, main, o.add(0, 1.2, 0), 14, 0.5, 0.08);
		double[] dist = {1.3, 1.85, 2.4};
		double[] rad = {1.15, 0.9, 0.62};
		for (int i = 0; i < 3; i++) {
			Fx.circleFx(c.w, eye.add(look.multiply(dist[i])).subtract(0, 0.3, 0), look, rgb, rad[i], 16 + i * 2);
		}
		Fx.circleFx(c.w, o.add(0, 0.06, 0), new net.minecraft.util.math.Vec3d(0, 1, 0), rgb, 1.9, 24);
		Tasks.repeat(5, 3, k -> {
			if (!c.live()) return;
			net.minecraft.util.math.Vec3d base = c.p.getPos();
			for (int i = 0; i < 3; i++) {
				double a = k * 0.9 + i * Math.PI * 2 / 3;
				c.w.spawnParticles(main, base.x + Math.cos(a) * 0.9, base.y + 0.3 * k, base.z + Math.sin(a) * 0.9, 1, 0, 0, 0, 0);
			}
		});
	}

	/** Есть ли в инвентаре начертанный круг; при consume=true забирает один. */
	private static boolean takeScroll(ServerPlayerEntity p, boolean consume) {
		for (int i = 0; i < p.getInventory().size(); i++) {
			ItemStack st = p.getInventory().getStack(i);
			if (st.isOf(com.arcanum.ModItems.CIRCLE_SCROLL)) {
				if (consume) st.decrement(1);
				return true;
			}
		}
		return false;
	}
}

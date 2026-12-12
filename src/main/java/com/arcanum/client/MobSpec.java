package com.arcanum.client;

import com.arcanum.Arcanum;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;

/** Описание модели моба из JSON (assets/arcanum/mobmodels/ID.json): части, кубики, анимации. */
public final class MobSpec {
	public static final class Anim {
		public String t;
		public int ax;
		public float amp = 1f, ph = 0f, sp = 0.6662f, f = 1f;
	}

	public static final class PartSpec {
		public String name, parent;
		public float[] pivot = new float[3], rot = new float[3];
		public final List<Anim> anims = new ArrayList<>();
		public final List<float[]> boxes = new ArrayList<>();   // ox, oy, oz, sx, sy, sz, u, v
	}

	public final String id;
	public float scale = 1f;
	public boolean translucent;
	public int tw = 64, th = 64;
	public final List<PartSpec> parts = new ArrayList<>();

	private static final Map<String, MobSpec> CACHE = new HashMap<>();
	private static final Map<String, EntityModelLayer> LAYERS = new HashMap<>();

	private MobSpec(String id) { this.id = id; }

	/** Есть ли у моба файл модели (иначе используем гуманоидный рендерер с его текстурой). */
	public static boolean exists(String id) {
		return MobSpec.class.getResource("/assets/arcanum/mobmodels/" + id + ".json") != null;
	}

	public static synchronized MobSpec get(String id) {
		MobSpec s = CACHE.get(id);
		if (s == null) {
			s = load(id);
			CACHE.put(id, s);
		}
		return s;
	}

	public static synchronized EntityModelLayer layer(String id) {
		return LAYERS.computeIfAbsent(id, k -> new EntityModelLayer(Arcanum.id(k), "main"));
	}

	private static float[] arr(JsonArray a) {
		float[] r = new float[a.size()];
		for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsFloat();
		return r;
	}

	private static MobSpec load(String id) {
		try (InputStream in = MobSpec.class.getResourceAsStream("/assets/arcanum/mobmodels/" + id + ".json")) {
			if (in == null) throw new IllegalStateException("Нет модели: " + id);
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			MobSpec s = new MobSpec(id);
			s.scale = o.get("scale").getAsFloat();
			s.translucent = o.has("translucent") && o.get("translucent").getAsBoolean();
			JsonArray tex = o.getAsJsonArray("tex");
			s.tw = tex.get(0).getAsInt();
			s.th = tex.get(1).getAsInt();
			for (JsonElement pe : o.getAsJsonArray("parts")) {
				JsonObject po = pe.getAsJsonObject();
				PartSpec p = new PartSpec();
				p.name = po.get("name").getAsString();
				p.parent = po.get("parent").isJsonNull() ? null : po.get("parent").getAsString();
				p.pivot = arr(po.getAsJsonArray("pivot"));
				p.rot = arr(po.getAsJsonArray("rot"));
				for (JsonElement ae : po.getAsJsonArray("anim")) {
					JsonObject ao = ae.getAsJsonObject();
					Anim a = new Anim();
					a.t = ao.get("t").getAsString();
					String ax = ao.has("ax") ? ao.get("ax").getAsString() : "x";
					a.ax = ax.equals("x") ? 0 : ax.equals("y") ? 1 : 2;
					if (ao.has("amp")) a.amp = ao.get("amp").getAsFloat();
					if (ao.has("ph")) a.ph = ao.get("ph").getAsFloat();
					if (ao.has("f")) a.f = ao.get("f").getAsFloat();
					a.sp = switch (a.t) { case "sway" -> 0.1f; case "bob" -> 0.2f; default -> 0.6662f; };
					if (ao.has("sp")) a.sp = ao.get("sp").getAsFloat();
					p.anims.add(a);
				}
				for (JsonElement be : po.getAsJsonArray("boxes")) {
					JsonObject bo = be.getAsJsonObject();
					float[] off = arr(bo.getAsJsonArray("o")), sz = arr(bo.getAsJsonArray("s")), uv = arr(bo.getAsJsonArray("uv"));
					p.boxes.add(new float[]{off[0], off[1], off[2], sz[0], sz[1], sz[2], uv[0], uv[1]});
				}
				s.parts.add(p);
			}
			return s;
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}

	public TexturedModelData createModelData() {
		ModelData md = new ModelData();
		Map<String, ModelPartData> data = new HashMap<>();
		for (PartSpec p : parts) {
			ModelPartBuilder b = ModelPartBuilder.create();
			for (float[] c : p.boxes) b.uv((int) c[6], (int) c[7]).cuboid(c[0], c[1], c[2], c[3], c[4], c[5]);
			ModelPartData parent = p.parent == null ? md.getRoot() : data.get(p.parent);
			data.put(p.name, parent.addChild(p.name, b, ModelTransform.of(p.pivot[0], p.pivot[1], p.pivot[2], p.rot[0], p.rot[1], p.rot[2])));
		}
		return TexturedModelData.of(md, tw, th);
	}
}

package com.arcanum.magic;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntConsumer;

/** Простой планировщик отложенных задач на серверном потоке. */
public final class Tasks {
	private static final class Entry {
		int t;
		final Runnable r;
		Entry(int t, Runnable r) { this.t = t; this.r = r; }
	}

	private static final List<Entry> LIST = new ArrayList<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			List<Entry> due = new ArrayList<>();
			for (Iterator<Entry> it = LIST.iterator(); it.hasNext(); ) {
				Entry e = it.next();
				if (--e.t <= 0) { due.add(e); it.remove(); }
			}
			for (Entry e : due) {
				try { e.r.run(); } catch (Throwable ex) { ex.printStackTrace(); }
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> LIST.clear());
	}

	public static void later(int ticks, Runnable r) {
		LIST.add(new Entry(Math.max(1, ticks), r));
	}

	/** body вызывается times раз с интервалом interval тиков; аргумент — номер шага с 0. */
	public static void repeat(int times, int interval, IntConsumer body) {
		for (int i = 0; i < times; i++) {
			final int k = i;
			later(i * interval + 1, () -> body.accept(k));
		}
	}
}

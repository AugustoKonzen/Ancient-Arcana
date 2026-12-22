package com.ancientarcana.magic;

import com.ancientarcana.AncientArcana;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Runs short delayed actions of spells (sequential spikes, summoning circles) on the server thread. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class SpellScheduler {
    private static final class Task {
        int delay;
        final Runnable action;

        Task(int delay, Runnable action) {
            this.delay = delay;
            this.action = action;
        }
    }

    private static final List<Task> TASKS = new ArrayList<>();

    private SpellScheduler() {}

    public static void schedule(int delay, Runnable action) {
        if (delay <= 0) action.run();
        else TASKS.add(new Task(delay, action));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || TASKS.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        TASKS.removeIf(task -> --task.delay <= 0 && due.add(task));
        due.forEach(task -> task.action.run());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        TASKS.clear();
    }
}

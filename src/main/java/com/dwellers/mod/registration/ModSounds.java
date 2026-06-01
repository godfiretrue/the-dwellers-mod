package com.dwellers.mod.registration;

import com.dwellers.mod.DwellersMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DwellersMod.MOD_ID);

    // Francisco normal
    public static final RegistryObject<SoundEvent> FRANCISCO_AMBIENT = reg("francisco_dweller_ambient");
    public static final RegistryObject<SoundEvent> FRANCISCO_HURT = reg("francisco_dweller_hurt");
    public static final RegistryObject<SoundEvent> FRANCISCO_DEATH = reg("francisco_dweller_death");
    public static final RegistryObject<SoundEvent> FRANCISCO_STEP = reg("francisco_step");
    public static final RegistryObject<SoundEvent> FRANCISCO_ROAR = reg("francisco_roar");
    public static final RegistryObject<SoundEvent> FRANCISCO_DISTANT_STEP = reg("francisco_distant_step");
    public static final RegistryObject<SoundEvent> FRANCISCO_ROAR_FAR = reg("francisco_roar_far");
    public static final RegistryObject<SoundEvent> FRANCISCO_ROAR_CLOSE = reg("francisco_roar_close");
    public static final RegistryObject<SoundEvent> FRANCISCO_BREATH = reg("francisco_breath");
    public static final RegistryObject<SoundEvent> FRANCISCO_RUBBLE = reg("francisco_rubble");
    public static final RegistryObject<SoundEvent> FRANCISCO_TREE_BREAK = reg("francisco_tree_break");
    public static final RegistryObject<SoundEvent> FRANCISCO_IDLE_GROAN = reg("francisco_idle_groan");

    // Francisco boss
    public static final RegistryObject<SoundEvent> FRANCISCO_BOSS_TRANSFORM = reg("francisco_boss_transform");
    public static final RegistryObject<SoundEvent> FRANCISCO_BOSS_INTRO = reg("francisco_boss_intro");
    public static final RegistryObject<SoundEvent> FRANCISCO_BOSS_LOOP = reg("francisco_boss_loop");
    public static final RegistryObject<SoundEvent> FRANCISCO_BOSS_FINAL = reg("francisco_boss_final");
    public static final RegistryObject<SoundEvent> FRANCISCO_BOSS_END = reg("francisco_boss_end");
    public static final RegistryObject<SoundEvent> FRANCISCO_BOSS_SLAM = reg("francisco_boss_slam");
    public static final RegistryObject<SoundEvent> FRANCISCO_ROOT_CAGE = reg("francisco_root_cage");
    public static final RegistryObject<SoundEvent> FRANCISCO_SHOCKWAVE = reg("francisco_shockwave");
    public static final RegistryObject<SoundEvent> FRANCISCO_DEBRIS_FALL = reg("francisco_debris_fall");
    public static final RegistryObject<SoundEvent> FRANCISCO_CORE_BREAK = reg("francisco_core_break");
    public static final RegistryObject<SoundEvent> FRANCISCO_BOSS_ROAR = reg("francisco_boss_roar");
    public static final RegistryObject<SoundEvent> FRANCISCO_BOSS_DEATH = reg("francisco_boss_death");

    // Kauan
    public static final RegistryObject<SoundEvent> KAUAN_STALK = reg("kauan_dweller_stalk");
    public static final RegistryObject<SoundEvent> KAUAN_AMBIENT = reg("kauan_dweller_ambient");
    public static final RegistryObject<SoundEvent> KAUAN_WHISPER = reg("kauan_whisper");
    public static final RegistryObject<SoundEvent> KAUAN_LAUGH = reg("kauan_laugh");
    public static final RegistryObject<SoundEvent> KAUAN_WHISPER_FAR = reg("kauan_whisper_far");
    public static final RegistryObject<SoundEvent> KAUAN_WHISPER_CLOSE = reg("kauan_whisper_close");
    public static final RegistryObject<SoundEvent> KAUAN_BREATH = reg("kauan_breath");
    public static final RegistryObject<SoundEvent> KAUAN_NECK_SNAP = reg("kauan_neck_snap");
    public static final RegistryObject<SoundEvent> KAUAN_SEEN_FREEZE = reg("kauan_seen_freeze");
    public static final RegistryObject<SoundEvent> KAUAN_DISAPPEAR = reg("kauan_disappear");
    public static final RegistryObject<SoundEvent> KAUAN_REAPPEAR = reg("kauan_reappear");
    public static final RegistryObject<SoundEvent> KAUAN_STARE_LOOP = reg("kauan_stare_loop");
    public static final RegistryObject<SoundEvent> KAUAN_FOOTSTEP_SINGLE = reg("kauan_footstep_single");
    public static final RegistryObject<SoundEvent> KAUAN_DOOR_TOUCH = reg("kauan_door_touch");

    // Enzo
    public static final RegistryObject<SoundEvent> ENZO_AMBIENT = reg("enzo_dweller_ambient");
    public static final RegistryObject<SoundEvent> ENZO_HURT = reg("enzo_dweller_hurt");
    public static final RegistryObject<SoundEvent> ENZO_BREATHE = reg("enzo_breathe");
    public static final RegistryObject<SoundEvent> ENZO_LAUGH = reg("enzo_laugh");
    public static final RegistryObject<SoundEvent> ENZO_BREATHE_FAST = reg("enzo_breathe_fast");
    public static final RegistryObject<SoundEvent> ENZO_CRAWL = reg("enzo_crawl");
    public static final RegistryObject<SoundEvent> ENZO_SCUTTLE = reg("enzo_scuttle");
    public static final RegistryObject<SoundEvent> ENZO_LUNGE = reg("enzo_lunge");
    public static final RegistryObject<SoundEvent> ENZO_CLAW_HIT = reg("enzo_claw_hit");
    public static final RegistryObject<SoundEvent> ENZO_RETREAT = reg("enzo_retreat");
    public static final RegistryObject<SoundEvent> ENZO_HIDE_RUSTLE = reg("enzo_hide_rustle");
    public static final RegistryObject<SoundEvent> ENZO_PAIN = reg("enzo_pain");
    public static final RegistryObject<SoundEvent> ENZO_WARNING_CLICK = reg("enzo_warning_click");

    // Ambient / General
    public static final RegistryObject<SoundEvent> DWELLER_PRESENCE_LOW = reg("dweller_presence_low");
    public static final RegistryObject<SoundEvent> TORCH_FLICKER = reg("torch_flicker");
    public static final RegistryObject<SoundEvent> DISTANT_BRANCH_SNAP = reg("distant_branch_snap");
    public static final RegistryObject<SoundEvent> FALSE_FOOTSTEP_LEFT = reg("false_footstep_left");
    public static final RegistryObject<SoundEvent> FALSE_FOOTSTEP_RIGHT = reg("false_footstep_right");
    public static final RegistryObject<SoundEvent> HEARTBEAT_LOW = reg("heartbeat_low");
    public static final RegistryObject<SoundEvent> STATIC_PULSE = reg("static_pulse");
    public static final RegistryObject<SoundEvent> DISTANT_WOOD_CREAK = reg("distant_wood_creak");
    public static final RegistryObject<SoundEvent> CAVE_AIR_SHIFT = reg("cave_air_shift");
    public static final RegistryObject<SoundEvent> LIGHT_FAIL_STING = reg("light_fail_sting");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name,
                () -> SoundEvent.createVariableRangeEvent(
                        new ResourceLocation(DwellersMod.MOD_ID, name)));
    }
}

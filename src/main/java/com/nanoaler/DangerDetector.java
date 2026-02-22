package com.nanoaler;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.world.World;

/**
 * Детектор опасностей. Проверяет различные условия каждый тик
 * и отключает игрока от сервера при обнаружении угрозы.
 *
 * Условия опасности:
 * 1. Энд: высота ниже Y = -10 (падение в войд)
 * 2. Обычный мир: высота ниже Y = -60 (падение в войд)
 * 3. Незер: высота ниже Y = -10 (падение в войд)
 * 4. Игрок в лаве
 * 5. Игрок горит и здоровье ниже 8 HP
 * 6. Высокая скорость падения (терминальная скорость вниз)
 */
public class DangerDetector {

    // ============================================================
    // НАСТРОЙКИ — измени под себя
    // ============================================================

    /** Включить проверку войда в Энде */
    private static final boolean CHECK_END_VOID = true;
    /** Минимальная Y-координата в Энде */
    private static final double END_VOID_Y = -10.0;

    /** Включить проверку войда в обычном мире */
    private static final boolean CHECK_OVERWORLD_VOID = true;
    /** Минимальная Y-координата в обычном мире */
    private static final double OVERWORLD_VOID_Y = -65.0;

    /** Включить проверку войда в Незере */
    private static final boolean CHECK_NETHER_VOID = true;
    /** Минимальная Y-координата в Незере */
    private static final double NETHER_VOID_Y = -10.0;

    /** Включить проверку лавы */
    private static final boolean CHECK_LAVA = true;

    /** Включить проверку огня + низкое здоровье */
    private static final boolean CHECK_FIRE_LOW_HP = true;
    /** Порог здоровья при горении (8.0 = 4 сердца) */
    private static final float FIRE_HEALTH_THRESHOLD = 8.0f;

    /** Включить проверку быстрого падения */
    private static final boolean CHECK_FAST_FALL = true;
    /** Скорость падения (блоков/тик), при которой срабатывает защита */
    private static final double FAST_FALL_SPEED = -1.5;
    /** Минимальная высота для проверки падения (не срабатывает у земли) */
    private static final double FAST_FALL_MIN_Y = 10.0;

    // Кулдаун чтобы не спамить отключениями
    private int cooldownTicks = 0;
    private static final int COOLDOWN_DURATION = 20; // 1 секунда

    public void tick(MinecraftClient client) {
        if (cooldownTicks > 0) {
            cooldownTicks--;
            return;
        }

        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) return;

        // Не проверяем в креативе и в режиме наблюдателя
        if (player.isCreative() || player.isSpectator()) return;

        String dangerReason = detectDanger(player, client.world);

        if (dangerReason != null) {
            disconnect(client, dangerReason);
            cooldownTicks = COOLDOWN_DURATION;
        }
    }

    /**
     * Проверяет все условия опасности.
     * @return описание опасности или null если безопасно
     */
    private String detectDanger(ClientPlayerEntity player, World world) {
        RegistryKey<World> dimension = world.getRegistryKey();
        double y = player.getY();
        double velocityY = player.getVelocity().y;

        // === ПРОВЕРКА ВОЙДА ===

        // Энд: падение в войд
        if (CHECK_END_VOID && dimension == World.END && y < END_VOID_Y) {
            return "§4[ЭНДЕ] §cПадение в войд! Y = " + String.format("%.1f", y);
        }

        // Обычный мир: падение в войд
        if (CHECK_OVERWORLD_VOID && dimension == World.OVERWORLD && y < OVERWORLD_VOID_Y) {
            return "§4[ОБЫЧНЫЙ МИР] §cПадение в войд! Y = " + String.format("%.1f", y);
        }

        // Незер: падение в войд
        if (CHECK_NETHER_VOID && dimension == World.NETHER && y < NETHER_VOID_Y) {
            return "§4[НЕЗЕР] §cПадение в войд! Y = " + String.format("%.1f", y);
        }

        // === ПРОВЕРКА ЛАВЫ ===

        float health = player.getHealth();

        if (CHECK_LAVA && player.isInLava()) {
            // Не отключаем если есть огнестойкость
            if (!player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
                return "§4[ЛАВА] §cИгрок в лаве!";
            }
        }

        // === ПРОВЕРКА ОГНЯ + НИЗКОЕ ЗДОРОВЬЕ ===

        if (CHECK_FIRE_LOW_HP && player.isOnFire() && health <= FIRE_HEALTH_THRESHOLD) {
            if (!player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
                return "§4[ОГОНЬ] §cИгрок горит при низком HP: " + String.format("%.1f", health);
            }
        }

        // === ПРОВЕРКА БЫСТРОГО ПАДЕНИЯ ===

        if (CHECK_FAST_FALL && velocityY < FAST_FALL_SPEED && y > FAST_FALL_MIN_Y) {
            // Не отключаем если игрок летит на элитрах или имеет slow falling
            if (!player.hasStatusEffect(StatusEffects.SLOW_FALLING)) {
                return "§4[ПАДЕНИЕ] §cСлишком быстрое падение! Скорость: "
                        + String.format("%.2f", velocityY) + " блок/тик";
            }
        }

        return null; // Безопасно
    }

    /**
     * Отключает игрока от сервера с указанием причины.
     */
    private void disconnect(MinecraftClient client, String reason) {
        DangerDisconnectMod.LOGGER.warn("[DangerDisconnect] ОТКЛЮЧЕНИЕ: {}", reason);

        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().getConnection().disconnect(
                    Text.literal("§6[DangerDisconnect] §fОбнаружена опасность!\n\n" + reason
                            + "\n\n§7Вы были отключены для сохранения инвентаря.")
            );
        }
    }
}

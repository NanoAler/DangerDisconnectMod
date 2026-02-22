package com.nanoaler;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DangerDisconnectMod implements ClientModInitializer {

    public static final String MOD_ID = "danger-disconnect";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Категория клавиш в меню управления (новый API с 1.21.9+) */
    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));

    /** Текущее состояние защиты */
    private static boolean protectionEnabled = true;

    /** Клавиша переключения (по умолчанию — R) */
    private static KeyBinding toggleKey;

    /** Нужно ли показать приветственное сообщение (с задержкой) */
    private static int welcomeMessageDelay = -1;

    public static boolean isProtectionEnabled() {
        return protectionEnabled;
    }

    public static void setProtectionEnabled(boolean enabled) {
        protectionEnabled = enabled;
    }

    @Override
    public void onInitializeClient() {
        LOGGER.info("[DangerDisconnect] Мод загружен! Защита от опасностей активна.");

        // Регистрация клавиши переключения (R по умолчанию)
        // Игрок может изменить её в Настройки -> Управление
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.danger-disconnect.toggle",       // ID
                InputUtil.Type.KEYSYM,                 // Тип ввода
                GLFW.GLFW_KEY_R,                       // Клавиша R
                CATEGORY                               // Категория (объект, не строка)
        ));

        DangerDetector detector = new DangerDetector();

        // При подключении к серверу — автоматически включаем защиту
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            protectionEnabled = true;
            welcomeMessageDelay = 40; // Показать сообщение через 2 секунды
            LOGGER.info("[DangerDisconnect] Подключение к серверу — защита ВКЛЮЧЕНА.");
        });

        // Основной тик
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Приветственное сообщение с задержкой
            if (welcomeMessageDelay > 0) {
                welcomeMessageDelay--;
            } else if (welcomeMessageDelay == 0) {
                welcomeMessageDelay = -1;
                if (client.player != null) {
                    client.player.sendMessage(
                            Text.literal("§6[DangerDisconnect] §aЗащита включена! §7Нажмите §f[R] §7для переключения."),
                            false
                    );
                }
            }

            // Обработка нажатия клавиши переключения
            while (toggleKey.wasPressed()) {
                protectionEnabled = !protectionEnabled;

                String status = protectionEnabled
                        ? "§6[DangerDisconnect] §a✔ Защита ВКЛЮЧЕНА"
                        : "§6[DangerDisconnect] §c✘ Защита ВЫКЛЮЧЕНА";

                if (client.player != null) {
                    client.player.sendMessage(Text.literal(status), false);
                }

                LOGGER.info("[DangerDisconnect] Защита: {}", protectionEnabled ? "ВКЛ" : "ВЫКЛ");
            }

            // Проверка опасностей — только если защита включена
            if (protectionEnabled && client.player != null && client.world != null && client.getNetworkHandler() != null) {
                detector.tick(client);
            }
        });
    }
}

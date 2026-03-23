package com.iot.bot;

import com.iot.bot.entity.BotUser;
import com.iot.bot.repository.BotUserRepository;
import com.iot.bot.repository.SensorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Component
public class MonitoringBot extends TelegramLongPollingBot {

    @Value("${bot.name}")
    private String botName;

    @Value("${bot.admin.id}")
    private Long adminId;

    private final SensorRepository sensorRepository;
    private final BotUserRepository botUserRepository;
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss (dd.MM.yyyy)");
    private final RestTemplate restTemplate = new RestTemplate();

    private boolean isWaitingForUsername = false;
    private boolean isGenerating = false;

    private final List<String> mainCommands = Arrays.asList("Статус", "Бенчмарк", "Старт Генерації", "Стоп", "Надати доступ", "Скасувати", "Список/Видалити");

    @Autowired
    public MonitoringBot(@Value("${bot.token}") String botToken,
                         SensorRepository sensorRepository,
                         BotUserRepository botUserRepository) {
        super(botToken);
        this.sensorRepository = sensorRepository;
        this.botUserRepository = botUserRepository;
    }

    @Override
    public String getBotUsername() { return botName; }

    @Override
    public void onUpdateReceived(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) return;

        String text = update.getMessage().getText();
        long chatId = update.getMessage().getChatId();
        String username = update.getMessage().getFrom().getUserName();

        boolean isAdmin = (chatId == adminId);
        Optional<BotUser> userOpt = botUserRepository.findByChatId(chatId);

        if (userOpt.isEmpty() && username != null && !isAdmin) {
            Optional<BotUser> pendingUser = botUserRepository.findByUsernameIgnoreCase(username);
            if (pendingUser.isPresent()) {
                BotUser user = pendingUser.get();
                user.setChatId(chatId);
                botUserRepository.save(user);
                userOpt = Optional.of(user);
            }
        }

        if (userOpt.isEmpty() && !isAdmin) {
            sendText(chatId, "Доступ обмежено. Username: @" + username + "\nЗверніться до адміністратора.");
            return;
        }

        if (isAdmin && isWaitingForUsername) {
            if (text.equals("Скасувати")) {
                isWaitingForUsername = false;
                sendMenu(chatId, "Дію скасовано.");
                return;
            }

            if (mainCommands.contains(text) || text.startsWith("/")) {
                isWaitingForUsername = false;
            } else {

                saveNewAllowedUser(text, chatId);
                isWaitingForUsername = false;
                return;
            }
        }

        switch (text) {
            case "/start":
                sendMenu(chatId, "Панель керування Smart City активована.");
                break;
            case "Статус":
                handleStatusRequest(chatId);
                break;
            case "Бенчмарк":
                callIngestion("run", chatId);
                break;
            case "Старт Генерації":
                isGenerating = true;
                callIngestion("start-realtime", chatId);
                sendMenu(chatId, "Генератор запущено.");
                break;
            case "Стоп":
                isGenerating = false;
                callIngestion("stop-realtime", chatId);
                sendMenu(chatId, "🔌 Генератор зупинено.");
                break;
            case "Список/Видалити":
                if (isAdmin) {
                    handleUserList(chatId);
                }
                break;
            case "Надати доступ":
                if (isAdmin) {
                    isWaitingForUsername = true;
                    sendCancelMenu(chatId, "Введіть Username користувача (без @):");
                }
                break;
            case "Скасувати":
                isWaitingForUsername = false; // Скидаємо прапорець очікування
                sendMenu(chatId, "Дію скасовано.");
                break;
            default:
                if (isAdmin && text.startsWith("🗑 ")) {
                    String userToDelete = text.replace("🗑 ", "").trim();
                    deleteUser(userToDelete, chatId);
                } else if (!text.equals("Скасувати")) {
                    sendText(chatId, "Будь ласка, використовуйте кнопки меню.");
                }
        }
    }

    private void sendMenu(long chatId, String text) {
        SendMessage message = new SendMessage(String.valueOf(chatId), text);
        ReplyKeyboardMarkup keyboardMarkup = new ReplyKeyboardMarkup();
        keyboardMarkup.setResizeKeyboard(true);

        List<KeyboardRow> keyboard = new ArrayList<>();

        KeyboardRow row1 = new KeyboardRow();
        row1.add(new KeyboardButton("Статус"));
        row1.add(new KeyboardButton("Бенчмарк"));
        keyboard.add(row1);

        KeyboardRow row2 = new KeyboardRow();
        row2.add(new KeyboardButton(isGenerating ? "Стоп" : "Старт Генерації"));
        keyboard.add(row2);

        if (chatId == adminId) {
            KeyboardRow adminRow = new KeyboardRow();
            adminRow.add(new KeyboardButton("Надати доступ"));
            adminRow.add(new KeyboardButton("Список/Видалити"));
            keyboard.add(adminRow);
        }

        keyboardMarkup.setKeyboard(keyboard);
        message.setReplyMarkup(keyboardMarkup);
        executeMessage(message);
    }

    private void sendCancelMenu(long chatId, String text) {
        SendMessage message = new SendMessage(String.valueOf(chatId), text);
        ReplyKeyboardMarkup keyboardMarkup = new ReplyKeyboardMarkup();
        keyboardMarkup.setResizeKeyboard(true);

        List<KeyboardRow> keyboard = new ArrayList<>();
        KeyboardRow row = new KeyboardRow();
        row.add(new KeyboardButton("Скасувати"));
        keyboard.add(row);

        keyboardMarkup.setKeyboard(keyboard);
        message.setReplyMarkup(keyboardMarkup);
        executeMessage(message);
    }

    private void saveNewAllowedUser(String targetUsername, long adminChatId) {
        String cleanUsername = targetUsername.replace("@", "").trim();
        
        if (botUserRepository.findByUsernameIgnoreCase(cleanUsername).isPresent()) {
            sendMenu(adminChatId, "Користувач @" + cleanUsername + " вже є у списку.");
            return;
        }

        BotUser newUser = new BotUser();
        newUser.setUsername(cleanUsername);
        newUser.setChatId(0L);
        botUserRepository.save(newUser);
        sendMenu(adminChatId, "Користувача @" + cleanUsername + " додано. Доступ відкриється після команди /start.");
    }

    private void handleStatusRequest(long chatId) {
        sensorRepository.findFirstByOrderByTimestampDesc().ifPresentOrElse(
                data -> {
                    String response = String.format(
                            "*Поточний стан:*\n🌡 Температура: *%.1f°C*\n💧 Вологість: *%.1f%%*\n⏰ Час: %s",
                            data.getTemperature(), data.getHumidity(), data.getTimestamp().format(formatter)
                    );
                    sendMarkdownText(chatId, response);
                },
                () -> sendText(chatId, "Дані в базі поки відсутні.")
        );
    }

    private void callIngestion(String endpoint, long chatId) {
        try {
            String url = "http://ingestion-service:8080/api/benchmark/" + endpoint;
            restTemplate.getForEntity(url, String.class);
            if (endpoint.equals("run")) {
                sendText(chatId, "Команда на бенчмарк надіслана.");
            }
        } catch (Exception e) {
            sendText(chatId, "Помилка Ingestion: " + e.getMessage());
        }
    }

    private void sendText(long chatId, String text) {
        executeMessage(new SendMessage(String.valueOf(chatId), text));
    }

    private void sendMarkdownText(long chatId, String text) {
        SendMessage m = new SendMessage(String.valueOf(chatId), text);
        m.setParseMode("Markdown");
        executeMessage(m);
    }

    private void executeMessage(SendMessage message) {
        try {
            execute(message);
        } catch (TelegramApiException e) {
            System.err.println("Помилка ТГ: " + e.getMessage());
        }
    }
    private void handleUserList(long chatId) {
        List<BotUser> users = botUserRepository.findAll();
        if (users.isEmpty()) {
            sendMenu(chatId, "Список користувачів порожній.");
            return;
        }

        SendMessage message = new SendMessage(String.valueOf(chatId), "Оберіть користувача для видалення:");
        ReplyKeyboardMarkup keyboardMarkup = new ReplyKeyboardMarkup();
        keyboardMarkup.setResizeKeyboard(true);
        keyboardMarkup.setOneTimeKeyboard(true);

        List<KeyboardRow> keyboard = new ArrayList<>();
        for (BotUser user : users) {
            KeyboardRow row = new KeyboardRow();
            row.add(new KeyboardButton("🗑 " + user.getUsername()));
            keyboard.add(row);
        }

        KeyboardRow cancelRow = new KeyboardRow();
        cancelRow.add(new KeyboardButton("Скасувати"));
        keyboard.add(cancelRow);

        keyboardMarkup.setKeyboard(keyboard);
        message.setReplyMarkup(keyboardMarkup);
        executeMessage(message);
    }

    private void deleteUser(String username, long adminChatId) {
        Optional<BotUser> userOpt = botUserRepository.findByUsernameIgnoreCase(username);
        if (userOpt.isPresent()) {
            botUserRepository.delete(userOpt.get());
            sendMenu(adminChatId, "Користувача @" + username + " видалено.");
        } else {
            sendMenu(adminChatId, "Користувача не знайдено.");
        }
    }
}
/*
 * *****************************************************************************
 * Copyright (C) 2014-2026 Dennis Sheirer
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 * ****************************************************************************
 */

package io.github.dsheirer.gui.settings.mqtt;

import io.github.dsheirer.gui.settings.SettingsPage;
import io.github.dsheirer.gui.settings.SettingsPageType;
import io.github.dsheirer.gui.settings.SettingsRow;
import io.github.dsheirer.gui.settings.SettingsSection;
import io.github.dsheirer.mqtt.GpsMqttPublisher;
import io.github.dsheirer.settings.Settings;
import io.github.dsheirer.settings.mqtt.MqttSettings;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import org.controlsfx.control.ToggleSwitch;
import org.eclipse.paho.client.mqttv3.MqttClient;

/**
 * MQTT settings: the broker, and publishing of DMR GPS/APRS position reports, emergency alarms and text messages, with
 * buttons that test the broker connection and send test messages.
 *
 * Text fields save when the user presses Enter or leaves the field, and only when the value is valid.
 */
public class MqttSettingsPage extends SettingsPage
{
    private final MqttSettings mMqttSettings;
    private final TextField mServerField = new TextField();
    private final TextField mClientIdField = new TextField();
    private final TextField mUserNameField = new TextField();
    private final PasswordField mPasswordField = new PasswordField();
    private final TextField mTopicField = new TextField();
    private final TextField mDestinationIdField = new TextField();
    private final TextField mAlarmTopicField = new TextField();
    private final TextField mTextTopicField = new TextField();
    private final Label mStatusLabel = new Label();
    private List<Button> mTestButtons;

    /**
     * Broker test actions
     */
    private enum TestAction {CONNECT, POSITION, ALARM, TEXT}

    /**
     * Constructs an instance
     * @param settings to edit
     */
    public MqttSettingsPage(Settings settings)
    {
        super(SettingsPageType.MQTT, settings);
        mMqttSettings = settings.getMqttSettings();

        SettingsSection broker = addSection("Broker");
        ToggleSwitch enabled = new ToggleSwitch();
        enabled.setSelected(mMqttSettings.isEnabled());
        enabled.selectedProperty().addListener((observable, oldValue, selected) -> mMqttSettings.setEnabled(selected));
        broker.addRow("Enable MQTT publishing", enabled)
            .defaultValue(enabled.selectedProperty(), MqttSettings.DEFAULT_ENABLED, enabled::setSelected)
            .help("Publishes decoded DMR position reports (ETSI UDT NMEA, Motorola LRRP and in-call GPS), emergency " +
                "alarms and text messages to an MQTT broker as JSON.");

        addTextRow(broker, "Server", mServerField, MqttSettings.DEFAULT_SERVER, mMqttSettings::getServer,
            mMqttSettings::setServer, MqttSettings::validateServer)
            .help("For example tcp://192.168.1.10:1883 or ssl://broker.example.com:8883");
        addTextRow(broker, "Client ID", mClientIdField, MqttSettings.DEFAULT_CLIENT_ID, mMqttSettings::getClientId,
            mMqttSettings::setClientId, value -> null);

        mUserNameField.setPromptText("Optional");
        addTextRow(broker, "User name", mUserNameField, "", mMqttSettings::getUserName, mMqttSettings::setUserName,
            value -> null);

        mPasswordField.setPromptText("Optional");
        mPasswordField.setPrefColumnCount(20);
        mPasswordField.setText(mMqttSettings.getPassword());
        mPasswordField.setOnAction(event -> savePassword());
        mPasswordField.focusedProperty().addListener((observable, oldValue, focused) -> {
            if(!focused)
            {
                savePassword();
            }
        });
        broker.addRow("Password", mPasswordField)
            .help("Stored in plain text in the Java preferences store, like the database password.");

        SettingsSection positions = addSection("Position Reports");
        addTextRow(positions, "Topic", mTopicField, MqttSettings.DEFAULT_TOPIC, mMqttSettings::getTopic,
            mMqttSettings::setTopic, MqttSettings::validateTopic);
        mDestinationIdField.setPromptText("All");
        addTextRow(positions, "Sent to IDs", mDestinationIdField, "", mMqttSettings::getDestinationIdFilterText,
            mMqttSettings::setDestinationIdFilterText, MqttSettings::validateIds)
            .help("DMR radio or talkgroup IDs, separated by commas, that a position report must be sent to, such as " +
                "an APRS gateway ID.  Leave empty to publish every position report.");

        SettingsSection alarms = addSection("Emergency Alarms");
        ToggleSwitch alarmEnabled = new ToggleSwitch();
        alarmEnabled.setSelected(mMqttSettings.isAlarmEnabled());
        alarmEnabled.selectedProperty().addListener((observable, oldValue, selected) ->
            mMqttSettings.setAlarmEnabled(selected));
        alarms.addRow("Publish emergency alarms", alarmEnabled)
            .defaultValue(alarmEnabled.selectedProperty(), MqttSettings.DEFAULT_ALARM_ENABLED,
                alarmEnabled::setSelected)
            .help("DMR calls flagged as emergency, with the radio's last known position when there is one.  Not " +
                "filtered by the Sent to IDs.");
        addTextRow(alarms, "Alarm topic", mAlarmTopicField, MqttSettings.DEFAULT_ALARM_TOPIC,
            mMqttSettings::getAlarmTopic, mMqttSettings::setAlarmTopic, MqttSettings::validateTopic);

        SettingsSection texts = addSection("Text Messages");
        ToggleSwitch textEnabled = new ToggleSwitch();
        textEnabled.setSelected(mMqttSettings.isTextEnabled());
        textEnabled.selectedProperty().addListener((observable, oldValue, selected) ->
            mMqttSettings.setTextEnabled(selected));
        texts.addRow("Publish text messages", textEnabled)
            .defaultValue(textEnabled.selectedProperty(), MqttSettings.DEFAULT_TEXT_ENABLED, textEnabled::setSelected)
            .help("DMR SMS and text messaging.  Not filtered by the Sent to IDs.");
        addTextRow(texts, "Text topic", mTextTopicField, MqttSettings.DEFAULT_TEXT_TOPIC,
            mMqttSettings::getTextTopic, mMqttSettings::setTextTopic, MqttSettings::validateTopic);

        SettingsSection test = addSection("Test");
        Button connect = createTestButton("Test Connection", TestAction.CONNECT);
        Button position = createTestButton("Send Test Position", TestAction.POSITION);
        Button alarm = createTestButton("Send Test Alarm", TestAction.ALARM);
        Button text = createTestButton("Send Test Text", TestAction.TEXT);
        mTestButtons = List.of(connect, position, alarm, text);
        FlowPane buttons = new FlowPane(6, 6, connect, position, alarm, text);
        test.addContent(buttons);
        mStatusLabel.setWrapText(true);
        test.addContent(mStatusLabel);
        test.addHelp("Tests use the values on this page with a separate client ID, so an active publisher connection " +
            "stays connected.  Test messages are marked as tests.");
    }

    /**
     * Adds a row with a text field that saves on Enter or when the field loses focus, when the value is valid, and
     * shows the validation error under the row otherwise.
     */
    private SettingsRow addTextRow(SettingsSection section, String label, TextField field, String defaultValue,
                                   Supplier<String> getter, Consumer<String> setter, Function<String,String> validator)
    {
        field.setText(getter.get());
        field.setPrefColumnCount(20);

        if(!defaultValue.isEmpty())
        {
            field.setPromptText(defaultValue);
        }

        Label error = new Label();
        error.getStyleClass().add("settings-error");
        error.setWrapText(true);
        error.setVisible(false);
        error.setManaged(false);

        Runnable apply = () -> {
            String message = validator.apply(field.getText());
            error.setText(message != null ? message : "");
            error.setVisible(message != null);
            error.setManaged(message != null);

            if(message == null && !field.getText().trim().equals(getter.get()))
            {
                setter.accept(field.getText());
                //Show the stored value, with any default applied for a blank entry
                field.setText(getter.get());
            }
        };

        field.setOnAction(event -> apply.run());
        field.focusedProperty().addListener((observable, oldValue, focused) -> {
            if(!focused)
            {
                apply.run();
            }
        });

        return section.addRow(label, field)
            .defaultValue(field.textProperty(), defaultValue, value -> {
                field.setText(value);
                apply.run();
            })
            .content(error);
    }

    private void savePassword()
    {
        if(!mPasswordField.getText().equals(mMqttSettings.getPassword()))
        {
            mMqttSettings.setPassword(mPasswordField.getText());
        }
    }

    private Button createTestButton(String label, TestAction action)
    {
        Button button = new Button(label);
        button.setOnAction(event -> runBrokerTest(action));
        return button;
    }

    /**
     * Validates the entered values.
     * @return error message or null when valid.
     */
    private String validate()
    {
        String error = MqttSettings.validateServer(mServerField.getText());

        if(error == null)
        {
            error = MqttSettings.validateTopic(mTopicField.getText() + mAlarmTopicField.getText() +
                mTextTopicField.getText());
        }

        if(error == null)
        {
            error = MqttSettings.validateIds(mDestinationIdField.getText());
        }

        return error;
    }

    private static String valueOrDefault(TextField field, String defaultValue)
    {
        return field.getText().isBlank() ? defaultValue : field.getText().trim();
    }

    /**
     * Connects to the broker using the entered settings on a background thread, optionally publishes a test position
     * report, alarm or text, and reports the outcome in the status label.
     * @param action to perform after connecting
     */
    private void runBrokerTest(TestAction action)
    {
        String error = validate();

        if(error != null)
        {
            mStatusLabel.setText("Test failed: " + error);
            return;
        }

        String server = valueOrDefault(mServerField, MqttSettings.DEFAULT_SERVER);
        String clientId = valueOrDefault(mClientIdField, MqttSettings.DEFAULT_CLIENT_ID) + "-test";
        String userName = mUserNameField.getText();
        String password = mPasswordField.getText();
        String topic;
        String payload;
        String sent;

        switch(action)
        {
            case TEXT ->
            {
                topic = valueOrDefault(mTextTopicField, MqttSettings.DEFAULT_TEXT_TOPIC);
                payload = GpsMqttPublisher.createTestText();
                sent = "Test text";
            }
            case ALARM ->
            {
                topic = valueOrDefault(mAlarmTopicField, MqttSettings.DEFAULT_ALARM_TOPIC);
                payload = GpsMqttPublisher.createTestAlarm();
                sent = "Test alarm";
            }
            case POSITION ->
            {
                topic = valueOrDefault(mTopicField, MqttSettings.DEFAULT_TOPIC);
                payload = GpsMqttPublisher.createTestMessage(MqttSettings.parseIds(mDestinationIdField.getText()));
                sent = "Test position report";
            }
            default ->
            {
                topic = null;
                payload = null;
                sent = null;
            }
        }

        mTestButtons.forEach(button -> button.setDisable(true));
        mStatusLabel.setText((payload != null ? "Sending to " : "Testing connection to ") + server + " ...");

        Thread.ofVirtual().name("mqtt-connection-test").start(() -> {
            String result;

            try
            {
                MqttClient client = GpsMqttPublisher.connect(server, clientId, userName, password);

                try
                {
                    if(payload != null)
                    {
                        client.publish(topic, payload.getBytes(StandardCharsets.UTF_8), 1, false);
                        result = sent + " sent to topic [" + topic + "]";
                    }
                    else
                    {
                        result = "Connection successful";
                    }
                }
                finally
                {
                    GpsMqttPublisher.closeQuietly(client);
                }
            }
            catch(Exception e)
            {
                result = (payload != null ? "Send failed: " : "Connection failed: ") + e.getMessage();
            }

            String status = result;
            Platform.runLater(() -> {
                mStatusLabel.setText(status);
                mTestButtons.forEach(button -> button.setDisable(false));
            });
        });
    }
}

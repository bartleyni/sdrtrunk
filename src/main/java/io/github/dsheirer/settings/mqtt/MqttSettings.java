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

package io.github.dsheirer.settings.mqtt;

import io.github.dsheirer.sample.Listener;
import io.github.dsheirer.settings.AbstractSettings;
import io.github.dsheirer.settings.Setting;
import io.github.dsheirer.settings.SettingsType;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Settings for publishing decoded DMR GPS/APRS position reports, emergency alarms and text messages to an MQTT broker.
 *
 * The values are stored in the same preferences node and keys as the earlier MQTT user preference, so existing
 * settings carry over.
 *
 * Note: the broker password is stored in plain text in the Java preferences store, as is the database password.
 */
public class MqttSettings extends AbstractSettings
{
    private static final Logger LOGGER = LoggerFactory.getLogger(MqttSettings.class);
    public static final boolean DEFAULT_ENABLED = false;
    public static final String DEFAULT_SERVER = "tcp://localhost:1883";
    public static final String DEFAULT_CLIENT_ID = "sdrtrunk";
    public static final String DEFAULT_TOPIC = "sdrtrunk/dmr/gps";
    public static final boolean DEFAULT_ALARM_ENABLED = true;
    public static final String DEFAULT_ALARM_TOPIC = "sdrtrunk/dmr/alarm";
    public static final boolean DEFAULT_TEXT_ENABLED = true;
    public static final String DEFAULT_TEXT_TOPIC = "sdrtrunk/dmr/text";

    /**
     * Constructs an instance
     * @param updateListener to receive notifications whenever these settings change
     */
    public MqttSettings(Listener<SettingsType> updateListener)
    {
        super(updateListener);
    }

    @Override
    public SettingsType getSettingsType()
    {
        return SettingsType.MQTT;
    }

    /**
     * Indicates if publishing to MQTT is enabled
     */
    public boolean isEnabled()
    {
        return Setting.MQTT_ENABLED.getBoolean(DEFAULT_ENABLED);
    }

    public void setEnabled(boolean enabled)
    {
        Setting.MQTT_ENABLED.putBoolean(enabled);
        notifySettingsUpdated();
    }

    /**
     * MQTT server URI, e.g. tcp://host:1883 or ssl://host:8883
     */
    public String getServer()
    {
        return Setting.MQTT_SERVER.get(DEFAULT_SERVER);
    }

    public void setServer(String server)
    {
        Setting.MQTT_SERVER.put(clean(server, DEFAULT_SERVER));
        notifySettingsUpdated();
    }

    /**
     * MQTT client ID
     */
    public String getClientId()
    {
        return Setting.MQTT_CLIENT_ID.get(DEFAULT_CLIENT_ID);
    }

    public void setClientId(String clientId)
    {
        Setting.MQTT_CLIENT_ID.put(clean(clientId, DEFAULT_CLIENT_ID));
        notifySettingsUpdated();
    }

    /**
     * MQTT user name, or empty when the broker does not require authentication.
     */
    public String getUserName()
    {
        return Setting.MQTT_USER_NAME.get("");
    }

    public void setUserName(String userName)
    {
        Setting.MQTT_USER_NAME.put(clean(userName, ""));
        notifySettingsUpdated();
    }

    /**
     * MQTT password, or empty when the broker does not require authentication.
     */
    public String getPassword()
    {
        return Setting.MQTT_PASSWORD.get("");
    }

    public void setPassword(String password)
    {
        Setting.MQTT_PASSWORD.put(password == null ? "" : password);
        notifySettingsUpdated();
    }

    /**
     * MQTT topic to publish GPS position reports to
     */
    public String getTopic()
    {
        return Setting.MQTT_TOPIC.get(DEFAULT_TOPIC);
    }

    public void setTopic(String topic)
    {
        Setting.MQTT_TOPIC.put(clean(topic, DEFAULT_TOPIC));
        notifySettingsUpdated();
    }

    /**
     * Indicates if DMR emergency alarms/calls are published (to the alarm topic)
     */
    public boolean isAlarmEnabled()
    {
        return Setting.MQTT_ALARM_ENABLED.getBoolean(DEFAULT_ALARM_ENABLED);
    }

    public void setAlarmEnabled(boolean enabled)
    {
        Setting.MQTT_ALARM_ENABLED.putBoolean(enabled);
        notifySettingsUpdated();
    }

    /**
     * MQTT topic to publish DMR emergency alarms/calls to
     */
    public String getAlarmTopic()
    {
        return Setting.MQTT_ALARM_TOPIC.get(DEFAULT_ALARM_TOPIC);
    }

    public void setAlarmTopic(String topic)
    {
        Setting.MQTT_ALARM_TOPIC.put(clean(topic, DEFAULT_ALARM_TOPIC));
        notifySettingsUpdated();
    }

    /**
     * Indicates if DMR text messages (SMS) are published (to the text topic)
     */
    public boolean isTextEnabled()
    {
        return Setting.MQTT_TEXT_ENABLED.getBoolean(DEFAULT_TEXT_ENABLED);
    }

    public void setTextEnabled(boolean enabled)
    {
        Setting.MQTT_TEXT_ENABLED.putBoolean(enabled);
        notifySettingsUpdated();
    }

    /**
     * MQTT topic to publish DMR text messages to
     */
    public String getTextTopic()
    {
        return Setting.MQTT_TEXT_TOPIC.get(DEFAULT_TEXT_TOPIC);
    }

    public void setTextTopic(String topic)
    {
        Setting.MQTT_TEXT_TOPIC.put(clean(topic, DEFAULT_TEXT_TOPIC));
        notifySettingsUpdated();
    }

    /**
     * Destination (TO) ID filter as entered by the user: a comma separated list of radio or talkgroup IDs.  An empty
     * filter publishes position reports sent to any destination.
     */
    public String getDestinationIdFilterText()
    {
        return Setting.MQTT_DESTINATION_ID_FILTER.get("");
    }

    public void setDestinationIdFilterText(String filter)
    {
        Setting.MQTT_DESTINATION_ID_FILTER.put(clean(filter, ""));
        notifySettingsUpdated();
    }

    /**
     * Parsed destination (TO) ID filter.
     * @return set of IDs, or an empty set to publish position reports sent to any destination.
     */
    public Set<Integer> getDestinationIdFilter()
    {
        return parseIds(getDestinationIdFilterText());
    }

    /**
     * Parses a comma, semicolon or whitespace separated list of integer IDs, ignoring any invalid entries.
     * @param text to parse
     * @return parsed IDs
     */
    public static Set<Integer> parseIds(String text)
    {
        if(text == null || text.isBlank())
        {
            return Collections.emptySet();
        }

        Set<Integer> ids = new TreeSet<>();

        for(String token: text.trim().split("[,;\\s]+"))
        {
            try
            {
                ids.add(Integer.parseInt(token));
            }
            catch(NumberFormatException nfe)
            {
                LOGGER.warn("Ignoring invalid MQTT destination ID filter value [" + token + "]");
            }
        }

        return ids;
    }

    /**
     * Checks a server URI.
     * @return error message, or null when the server is valid or blank (blank uses the default).
     */
    public static String validateServer(String server)
    {
        if(server != null && !server.isBlank() && !server.trim().matches("(?i)(tcp|ssl|ws|wss)://.+"))
        {
            return "The server must start with tcp://, ssl://, ws:// or wss://";
        }

        return null;
    }

    /**
     * Checks a publish topic.
     * @return error message, or null when the topic is valid or blank (blank uses the default).
     */
    public static String validateTopic(String topic)
    {
        if(topic != null && (topic.contains("+") || topic.contains("#")))
        {
            return "Topics can't contain the MQTT wildcard characters + or #";
        }

        return null;
    }

    /**
     * Checks a destination ID filter.
     * @return error message, or null when the filter is valid or blank.
     */
    public static String validateIds(String ids)
    {
        if(ids != null && !ids.isBlank() && !ids.trim().matches("\\d+([,;\\s]+\\d+)*"))
        {
            return "Enter numeric IDs separated by commas";
        }

        return null;
    }

    /**
     * Trims the value and substitutes the default when the value is null or blank.
     */
    private static String clean(String value, String defaultValue)
    {
        return (value == null || value.isBlank()) ? defaultValue : value.trim();
    }
}

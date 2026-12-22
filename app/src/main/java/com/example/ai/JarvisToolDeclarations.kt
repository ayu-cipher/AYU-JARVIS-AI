package com.example.ai

import org.json.JSONArray
import org.json.JSONObject

/**
 * Shared structured function declarations for both Gemini REST API and Gemini Live WebSocket.
 * Only predefined, validated Android functions are exposed — never arbitrary shell or code execution.
 */
object JarvisToolDeclarations {

    const val ACTION_OPEN_APP = "open_app"
    const val ACTION_YOUTUBE_SEARCH = "youtube_search"
    const val ACTION_CHECK_BATTERY = "check_battery"
    const val ACTION_GET_DATE_TIME = "get_date_time"
    const val ACTION_CHECK_CONNECTIVITY = "check_connectivity"
    const val ACTION_ADJUST_VOLUME = "adjust_volume"
    const val ACTION_TOGGLE_FLASHLIGHT = "toggle_flashlight"
    const val ACTION_OPEN_SYSTEM_SETTINGS = "open_system_settings"
    const val ACTION_SET_ALARM = "set_alarm"
    const val ACTION_SET_REMINDER = "set_reminder"
    const val ACTION_GET_DEVICE_INFO = "get_device_info"
    const val ACTION_NAVIGATE_SYSTEM = "navigate_system"

    fun buildFunctionDeclarationsJson(): JSONArray {
        return JSONArray().apply {
            put(
                functionDecl(
                    name = ACTION_OPEN_APP,
                    description = "Opens an installed Android app such as YouTube, Instagram, Chrome, WhatsApp, Settings, Camera, Gallery, Maps, or Telegram.",
                    properties = JSONObject().apply {
                        put("app_name", stringProp("Common name of the app to open, e.g. YouTube, Instagram, Chrome, WhatsApp, Settings, Camera, Gallery."))
                    },
                    required = listOf("app_name")
                )
            )
            put(
                functionDecl(
                    name = ACTION_YOUTUBE_SEARCH,
                    description = "Opens YouTube and searches for a specified topic or video query.",
                    properties = JSONObject().apply {
                        put("query", stringProp("Search query for YouTube, e.g. Python tutorials or Android development."))
                    },
                    required = listOf("query")
                )
            )
            put(
                functionDecl(
                    name = ACTION_CHECK_BATTERY,
                    description = "Reads the device's current battery percentage and charging status."
                )
            )
            put(
                functionDecl(
                    name = ACTION_GET_DATE_TIME,
                    description = "Reads the device's current local date, day of week, and time."
                )
            )
            put(
                functionDecl(
                    name = ACTION_CHECK_CONNECTIVITY,
                    description = "Checks whether the phone is connected to the internet via Wi-Fi or mobile data."
                )
            )
            put(
                functionDecl(
                    name = ACTION_ADJUST_VOLUME,
                    description = "Adjusts the device media volume up, down, mute, or to a percentage between 0 and 100.",
                    properties = JSONObject().apply {
                        put("direction", stringProp("One of: up, down, mute, max, set"))
                        put("percent", stringProp("Optional target volume percentage from 0 to 100 when direction is set"))
                    },
                    required = listOf("direction")
                )
            )
            put(
                functionDecl(
                    name = ACTION_TOGGLE_FLASHLIGHT,
                    description = "Turns the device camera flashlight/torch on or off where supported.",
                    properties = JSONObject().apply {
                        put("enabled", stringProp("true to turn flashlight on, false to turn it off"))
                    },
                    required = listOf("enabled")
                )
            )
            put(
                functionDecl(
                    name = ACTION_OPEN_SYSTEM_SETTINGS,
                    description = "Opens a specific Android system settings screen.",
                    properties = JSONObject().apply {
                        put("setting_type", stringProp("One of: wifi, bluetooth, display, sound, accessibility, app_settings, general"))
                    },
                    required = listOf("setting_type")
                )
            )
            put(
                functionDecl(
                    name = ACTION_SET_ALARM,
                    description = "Sets an alarm using the Android Clock app. Always asks the user for confirmation before saving.",
                    properties = JSONObject().apply {
                        put("hour", stringProp("Hour in 24-hour format (0-23)"))
                        put("minute", stringProp("Minute (0-59)"))
                        put("label", stringProp("Optional short label for the alarm"))
                    },
                    required = listOf("hour", "minute")
                )
            )
            put(
                functionDecl(
                    name = ACTION_SET_REMINDER,
                    description = "Creates a calendar reminder/event draft using the Android Calendar app after user confirmation.",
                    properties = JSONObject().apply {
                        put("title", stringProp("Reminder title"))
                        put("minutes_from_now", stringProp("Optional minutes from now to schedule the reminder (default 60)"))
                    },
                    required = listOf("title")
                )
            )
            put(
                functionDecl(
                    name = ACTION_GET_DEVICE_INFO,
                    description = "Reads basic supported Android device information such as manufacturer, model, and Android version."
                )
            )
            put(
                functionDecl(
                    name = ACTION_NAVIGATE_SYSTEM,
                    description = "Performs global Android navigation such as back, home, or recent apps. Requires the optional Accessibility helper for back and recents.",
                    properties = JSONObject().apply {
                        put("navigation_action", stringProp("One of: back, home, recents"))
                    },
                    required = listOf("navigation_action")
                )
            )
        }
    }

    fun buildToolsWrapper(): JSONArray {
        return JSONArray().apply {
            put(JSONObject().put("functionDeclarations", buildFunctionDeclarationsJson()))
        }
    }

    private fun functionDecl(
        name: String,
        description: String,
        properties: JSONObject? = null,
        required: List<String> = emptyList()
    ): JSONObject {
        return JSONObject().apply {
            put("name", name)
            put("description", description)
            if (properties != null && properties.length() > 0) {
                put("parameters", JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", properties)
                    if (required.isNotEmpty()) {
                        put("required", JSONArray(required))
                    }
                })
            }
        }
    }

    private fun stringProp(description: String): JSONObject {
        return JSONObject()
            .put("type", "STRING")
            .put("description", description)
    }
}

# Keep the reflection entry point and Gson-serialized MCP data classes for release builds.
-keep class org.telegram.mcp.McpEntryPoint { public static void openSettings(android.app.Activity); }
-keep class org.telegram.mcp.core.** { *; }
-keep class org.telegram.mcp.McpInitProvider { *; }

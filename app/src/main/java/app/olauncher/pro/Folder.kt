package app.olauncher.pro

import org.json.JSONArray
import org.json.JSONObject

data class FolderApp(
    val label: String,
    val packageName: String,
    val activityClassName: String?,
    val user: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("label", label)
        .put("packageName", packageName)
        .put("activityClassName", activityClassName ?: "")
        .put("user", user)

    companion object {
        fun fromJson(obj: JSONObject): FolderApp = FolderApp(
            label = obj.optString("label", ""),
            packageName = obj.optString("packageName", ""),
            activityClassName = obj.optString("activityClassName", "").takeIf { it.isNotBlank() },
            user = obj.optString("user", ""),
        )
    }
}

data class Folder(
    val id: String,
    val name: String,
    val apps: List<FolderApp>,
) {
    fun toJson(): JSONObject {
        val arr = JSONArray()
        apps.forEach { arr.put(it.toJson()) }
        return JSONObject()
            .put("id", id)
            .put("name", name)
            .put("apps", arr)
    }

    companion object {
        const val PACKAGE_PREFIX = "olauncher.folder:"

        fun makePackage(id: String): String = "$PACKAGE_PREFIX$id"

        fun isFolderPackage(pkg: String?): Boolean = pkg?.startsWith(PACKAGE_PREFIX) == true

        fun folderId(pkg: String): String = pkg.removePrefix(PACKAGE_PREFIX)

        fun fromJson(obj: JSONObject): Folder {
            val arr = obj.optJSONArray("apps") ?: JSONArray()
            val apps = (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { FolderApp.fromJson(it) }
            }
            return Folder(
                id = obj.getString("id"),
                name = obj.optString("name", "Folder"),
                apps = apps,
            )
        }
    }
}

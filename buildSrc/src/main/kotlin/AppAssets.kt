data class Asset(
    val fileName: String,
    val url: String?
)

data class AssetLocation(
    val expectedAssets: List<Asset>
)

object AppAssets {

    // Must match PRAGMA user_version written by tools/build_db.py (DB_VERSION)
    const val AppDataDatabaseVersion = 101
    const val AppDataAssetFileName = "hanzi-dojo-data-v$AppDataDatabaseVersion.sqlite"

    // Assets are bundled in the repository (no download step)
    val CommonAssetsLocation = AssetLocation(
        expectedAssets = listOf(
            Asset(fileName = AppDataAssetFileName, url = null)
        )
    )

    val AndroidAssetsLocation = AssetLocation(expectedAssets = emptyList())

}

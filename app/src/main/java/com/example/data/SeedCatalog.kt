package com.example.data

import com.example.data.model.DisplaySettingsData
import com.example.data.model.Product
import com.example.data.model.ShopConfigData

object SeedCatalog {
    const val HEADLINE_TEXT = "Jualen Online Etam Muara Bengkal"
    const val ADMIN_EMAIL = "usencan23@gmail.com"
    const val DEV_EMAIL = "hppapaksamsung@gmail.com"
    const val HERO_IMAGE_PATH = "/src/assets/images/hero_karsa_living_1798157066731.jpg"

    val DEFAULT_DISPLAY_SETTINGS = DisplaySettingsData(
        headlineText = HEADLINE_TEXT,
        subheadlineText = "Odeh etam juelen untuk orang Muara Bengkal dan sekitarnya",
        announcementText = "",
        themePreset = "pinus",
        headlineRgbAnimation = true,
        showStoreChips = true,
        showStoryBanner = true,
        storyTitle = "Belanja lokal lebih dekat di Muara Bengkal.",
        showFooter = true,
        gridColumnsPhone = 2,
    )

    val DEFAULT_SHOP_CONFIG = ShopConfigData(
        storeName = "JOEMBE",
        tagline = "Jualen Online Etam Muara Bengkal — belanja kebutuhan harian dan produk pilihan lokal dengan praktis.",
        whatsappNumber = "081280004512",
        bankAccountInfo = "BCA 8010-4452-918 a.n. JOEMBE",
        freeShippingThreshold = 500_000L,
        defaultShippingFee = 25_000L,
    )

    val SEED_PRODUCTS: List<Product> = listOf(
        Product(
            id = "dripper-server-keramik-bintik",
            name = "Dripper & Server Keramik Bintik",
            category = "Kopi & Teh",
            material = "Stoneware Yogyakarta",
            price = 385_000L,
            stock = 14L,
            imageUrl = "/src/assets/images/prod_ceramic_pourover_1798157067550.jpg",
            description = "Set alat seduh manual ukuran 02 berbahan stoneware bertemperatur tinggi dengan glasir bintik pasir halus. Menjaga suhu air tetap stabil selama proses ekstraksi kopi pour-over dan dilengkapi server kaca tahan panas kapasitas 500 ml.",
            variants = listOf("Putih Bintik", "Pasir Hangat", "Set Lengkap + Filter"),
            featured = true,
            active = true,
        ),
        Product(
            id = "set-cangkir-stoneware-dua-warna",
            name = "Set Cangkir Stoneware Dua Warna",
            category = "Keramik",
            material = "Stoneware Kasongan",
            price = 245_000L,
            stock = 22L,
            imageUrl = "/src/assets/images/prod_stoneware_mug_1798157067295.jpg",
            description = "Sepasang cangkir kopi buatan tangan dengan roda putar tradisional. Setiap cangkir berkapasitas 220 ml dengan kombinasi glasir arang matte dan pasir alami, nyaman digenggam untuk kopi pagi maupun teh sore.",
            variants = listOf("Pasang Arang & Pasir", "Dua Arang Matte", "Dua Pasir Alami"),
            featured = true,
            active = true,
        ),
        Product(
            id = "tas-tote-kulit-nabati-espresso",
            name = "Tas Tote Kulit Nabati Espresso",
            category = "Tas & Kulit",
            material = "Kulit Sapi Full-Grain Garut",
            price = 890_000L,
            stock = 6L,
            imageUrl = "/src/assets/images/prod_leather_tote_1798157067869.jpg",
            description = "Tas jinjing harian berstruktur tegas dari kulit sapi samak nabati yang akan membentuk patina khas seiring pemakaian. Muat laptop hingga 14 inci, dilengkapi saku dalam berresleting dan paku keling kuningan padat.",
            variants = listOf("Espresso Gelap", "Cokelat Tanah"),
            featured = true,
            active = true,
        ),
        Product(
            id = "pouch-kanvas-waxed-pinus",
            name = "Pouch Kanvas Waxed Pinus",
            category = "Tas & Kulit",
            material = "Kanvas 16oz & Kuningan",
            price = 215_000L,
            stock = 19L,
            imageUrl = "/src/assets/images/prod_canvas_pouch_1798157067732.jpg",
            description = "Kantong serbaguna tahan percikan air dari kanvas tebal berlapis lilin alami dengan tarikan resleting kuningan. Cocok untuk menyimpan pengisi daya, alat tulis, perlengkapan mandi perjalanan, maupun aksesori kamera.",
            variants = listOf("Hijau Pinus", "Arang Abu", "Pasir Kering"),
            featured = false,
            active = true,
        ),
        Product(
            id = "lilin-kedelai-amber-cendana",
            name = "Lilin Kedelai Amber & Cendana",
            category = "Aroma",
            material = "Lilin Kedelai Alami 220g",
            price = 185_000L,
            stock = 28L,
            imageUrl = "/src/assets/images/prod_botanical_candle_1798157068057.jpg",
            description = "Lilin aromaterapi tuang tangan dari 100% lilin kedelai dengan sumbu katun tanpa timbal dan tutup kayu walnut. Memadukan aroma hangat kayu cendana, akar wangi, serta sedikit sentuhan kulit jeruk segar dengan waktu bakar sekitar 45 jam.",
            variants = listOf("Cendana & Vetiver", "Daun Teh & Cedar", "Kopi & Kayu Manis"),
            featured = false,
            active = true,
        ),
        Product(
            id = "nampan-saji-kayu-jati-solid",
            name = "Nampan Saji Kayu Jati Solid",
            category = "Kayu & Rumah",
            material = "Kayu Jati Perhutani Jepara",
            price = 320_000L,
            stock = 9L,
            imageUrl = "",
            description = "Nampan meja makan berbahan satu bilah kayu jati solid tanpa sambungan lem, diselesaikan dengan minyak makanan alami (food-grade beeswax). Dirancang presisi untuk menyajikan set seduh kopi, teh, maupun hidangan sarapan.",
            variants = listOf("Ukuran M (32 × 20 cm)", "Ukuran L (42 × 26 cm)"),
            featured = false,
            active = true,
        ),
    )
}

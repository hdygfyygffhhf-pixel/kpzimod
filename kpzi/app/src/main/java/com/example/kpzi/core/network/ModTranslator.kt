package com.example.kpzi.core.network

/**
 * Non-destructive client-side Thai translation helper for Stardew Valley & Nexus Mods metadata.
 * Original cached/remote text is never overwritten.
 */
data class ModTranslationResult(
    val translatedText: String,
    val isAlreadyThai: Boolean,
    val translatedPhraseCount: Int,
)

object ModTranslator {

    private data class PhraseRule(
        val pattern: Regex,
        val thai: String,
    )

    private val thaiScriptRegex = Regex("""[\u0E00-\u0E7F]""")

    private val phraseDefinitions: List<Pair<String, String>> = listOf(
        // Multi-word sentence starters & modding frameworks
        "Generic Mod Config Menu" to "เมนูตั้งค่ามอด (GMCM)",
        "Stardew Valley Expanded" to "Stardew Valley Expanded (ส่วนเสริมขนาดใหญ่)",
        "Requires Content Patcher" to "ต้องใช้ Content Patcher",
        "Farm Type Manager" to "Farm Type Manager (ตัวจัดการประเภทฟาร์ม)",
        "Content Patcher" to "Content Patcher",
        "Stardew Valley 1.6" to "Stardew Valley เวอร์ชัน 1.6",
        "Stardew Valley" to "Stardew Valley",
        "Requires SMAPI" to "ต้องใช้ SMAPI",
        "Content Pack" to "แพ็กเนื้อหา (Content Pack)",
        "This mod adds" to "มอดนี้จะเพิ่ม",
        "This mod replaces" to "มอดนี้จะปรับเปลี่ยน",
        "This mod allows you to" to "มอดนี้ช่วยให้คุณสามารถ",
        "This mod fixes" to "มอดนี้แก้ไขปัญหา",
        "This mod changes" to "มอดนี้เปลี่ยนแปลง",
        "This mod includes" to "มอดนี้ประกอบด้วย",
        "Allows you to" to "ช่วยให้คุณสามารถ",
        "Lets you" to "ช่วยให้คุณ",
        "Enable or disable" to "เปิดหรือปิดใช้งาน",
        "Compatible with" to "รองรับการใช้งานร่วมกับ",
        "Designed for" to "ออกแบบมาสำหรับ",
        "Updated for" to "อัปเดตสำหรับ",
        "No longer needed" to "ไม่จำเป็นต้องใช้แล้ว",
        "Works in multiplayer" to "ใช้งานในโหมดเล่นหลายคนได้",
        "Multiplayer compatible" to "รองรับโหมดเล่นหลายคน",
        "Split-screen" to "เล่นแบบแบ่งหน้าจอ",
        "Quality of life" to "อำนวยความสะดวกในการเล่น (QoL)",
        "Quality-of-life" to "อำนวยความสะดวกในการเล่น (QoL)",
        "User interface" to "หน้าต่างผู้ใช้ (UI)",
        "Foraging and Farming" to "เกษตรและการหาของป่า",
        "Visuals and Graphics" to "กราฟิกและงานภาพ",
        "Livestock and Animals" to "ปศุสัตว์และสัตว์เลี้ยง",
        "Modding Tools" to "เครื่องมือทำมอด",
        "Heart events" to "อีเวนต์หัวใจ",
        "NPC locations" to "ตำแหน่งของ NPC",
        "Community Center" to "ศูนย์ชุมชน (Community Center)",
        "Skull Cavern" to "ถ้ำกะโหลก (Skull Cavern)",
        "Ginger Island" to "เกาะขิง (Ginger Island)",
        "Pelican Town" to "เมืองเพลิแกน (Pelican Town)",
        "Greenhouse" to "เรือนกระจก",
        "Artisan goods" to "สินค้าแปรรูป",
        "Shipping bin" to "กล่องส่งขายของ",
        "Treasure chest" to "หีบสมบัติ",
        "Energy bar" to "แถบพลังงาน",
        "Health bar" to "แถบพลังชีวิต",
        "Movement speed" to "ความเร็วในการเคลื่อนที่",
        "Time speed" to "ความเร็วของเวลา",
        "Gift tastes" to "ของขวัญที่ชอบ",
        "Press F1" to "กดปุ่ม F1",
        "Look up anything" to "ค้นหาข้อมูลทุกอย่างในเกม",

        // Common modding section headers & verbs
        "Requirements" to "สิ่งที่ต้องติดตั้งเพิ่มเติม",
        "Installation" to "วิธีติดตั้ง",
        "Description" to "รายละเอียด",
        "Features" to "คุณสมบัติเด่น",
        "Compatibility" to "ความเข้ากันได้",
        "Configuration" to "การตั้งค่า",
        "Permissions" to "สิทธิ์การใช้งาน",
        "Changelog" to "บันทึกการเปลี่ยนแปลง",
        "Optional" to "ตัวเลือกเสริม",
        "Required" to "จำเป็นต้องมี",
        "Requires" to "ต้องใช้",
        "Configurable" to "ปรับแต่งค่าได้",
        "Customizable" to "ปรับแต่งได้เอง",
        "Multiplayer" to "รองรับเล่นหลายคน",
        "Replaces" to "ปรับเปลี่ยน",
        "Replaced" to "ถูกปรับเปลี่ยน",
        "Overhauls" to "ปรับโฉมใหม่",
        "Overhaul" to "ปรับโฉมใหม่",
        "Improves" to "ปรับปรุงให้ดีขึ้น",
        "Enhances" to "เสริมประสิทธิภาพ",
        "Removes" to "ลบออก",
        "Increases" to "เพิ่มระดับ",
        "Decreases" to "ลดระดับ",
        "Automates" to "ทำให้ทำงานอัตโนมัติ",
        "Automate" to "ทำงานอัตโนมัติ",
        "Reimagines" to "ออกแบบใหม่",
        "Reimagined" to "ที่ออกแบบใหม่",
        "Expands" to "ขยายเนื้อหา",
        "Expansion" to "ส่วนเสริมขยายโลก",
        "Adds" to "เพิ่ม",
        "Add" to "เพิ่ม",
        "Fixes" to "แก้ไขบั๊ก",
        "Fix" to "แก้ไข",
        "Allows" to "อนุญาตให้",
        "Shows" to "แสดง",
        "Displays" to "แสดงผล",
        "Changes" to "เปลี่ยน",
        "Includes" to "รวมถึง",
        "Supports" to "รองรับ",
        "Support" to "รองรับ",

        // Nouns & Stardew domain terms
        "Android" to "แอนดรอยด์",
        "Framework" to "เฟรมเวิร์กหลัก",
        "Library" to "ไลบรารี",
        "Translation" to "ฉบับแปลภาษา",
        "Translated" to "แปลภาษาแล้ว",
        "Portraits" to "ภาพตัวละคร",
        "Portrait" to "ภาพตัวละคร",
        "Sprites" to "สไปรต์ตัวละคร/ไอเทม",
        "Sprite" to "สไปรต์",
        "Textures" to "พื้นผิวภาพ",
        "Texture" to "พื้นผิวภาพ",
        "Recolor" to "ปรับโทนสีใหม่",
        "Aesthetic" to "สไตล์สวยงาม",
        "Vanilla" to "เกมต้นฉบับ",
        "Villagers" to "ชาวบ้าน",
        "Villager" to "ชาวบ้าน",
        "Dialogue" to "บทสนทนา",
        "Festivals" to "เทศกาล",
        "Festival" to "เทศกาล",
        "Marriage" to "การแต่งงาน",
        "Romance" to "ความสัมพันธ์และจีบตัวละคร",
        "Locations" to "สถานที่",
        "Location" to "สถานที่",
        "Buildings" to "สิ่งปลูกสร้าง",
        "Building" to "สิ่งปลูกสร้าง",
        "Furniture" to "เฟอร์นิเจอร์",
        "Wallpaper" to "วอลเปเปอร์",
        "Flooring" to "พื้นห้อง",
        "Clothing" to "เสื้อผ้า",
        "Outfits" to "ชุดแต่งกาย",
        "Hairstyles" to "ทรงผม",
        "Seasons" to "ฤดูกาล",
        "Season" to "ฤดูกาล",
        "Weather" to "สภาพอากาศ",
        "Greenhouse" to "เรือนกระจก",
        "Farmhouse" to "บ้านฟาร์ม",
        "Crops" to "พืชผล",
        "Crop" to "พืชผล",
        "Seeds" to "เมล็ดพันธุ์",
        "Trees" to "ต้นไม้",
        "Flowers" to "ดอกไม้",
        "Animals" to "สัตว์เลี้ยงในฟาร์ม",
        "Pets" to "สัตว์เลี้ยง",
        "Machines" to "เครื่องจักรแปรรูป",
        "Machine" to "เครื่องจักรแปรรูป",
        "Chests" to "หีบเก็บของ",
        "Chest" to "หีบเก็บของ",
        "Inventory" to "ช่องเก็บของ",
        "Backpack" to "กระเป๋าเป้",
        "Recipes" to "สูตรอาหาร/คราฟต์",
        "Recipe" to "สูตร",
        "Crafting" to "การคราฟต์",
        "Cooking" to "การทำอาหาร",
        "Fishing" to "การตกปลา",
        "Mining" to "การขุดเหมือง",
        "Combat" to "การต่อสู้",
        "Weapons" to "อาวุธ",
        "Tools" to "เครื่องมือ",
        "Tooltips" to "คำอธิบายป๊อปอัป",
        "Tooltip" to "คำอธิบายป๊อปอัป",
        "Schedule" to "ตารางเวลา",
        "Calendar" to "ปฏิทิน",
        "Quests" to "เควสต์",
        "Quest" to "เควสต์",
        "Events" to "อีเวนต์",
        "Event" to "อีเวนต์",
        "Bundles" to "บันเดิล",
        "Monsters" to "มอนสเตอร์",
        "Items" to "ไอเทม",
        "Item" to "ไอเทม",
        "Maps" to "แผนที่",
        "Map" to "แผนที่",
        "Farm" to "ฟาร์ม",
        "Fish" to "ปลา",
        "Barn" to "โรงนา",
        "Coop" to "เล้าไก่",
        "Shed" to "โรงเก็บของ",
        "Horse" to "ม้า",
        "Stamina" to "ค่าพลังกาย",
        "Health" to "พลังชีวิต",
        "Energy" to "พลังงาน",
        "Money" to "เงิน",
        "Gold" to "ทอง",
        "Cheats" to "มอดโกง",
        "Hotkey" to "ปุ่มลัด",
        "Menu" to "เมนู",
        "Config" to "ไฟล์ตั้งค่า",
        "Bug" to "บั๊ก",
        "Bugs" to "บั๊ก",
        "New" to "ใหม่",
        "Custom" to "แบบกำหนดเอง",
        "Simple" to "เรียบง่าย",
        "Easy" to "ใช้งานง่าย",
        "Complete" to "ครบถ้วน",
        "Better" to "ที่ดีขึ้น",
        "Faster" to "เร็วขึ้น",
        "Automatic" to "อัตโนมัติ",
        "Automatically" to "โดยอัตโนมัติ",
        "Various" to "หลากหลาย",
        "Several" to "หลายรายการ",
        "Multiple" to "หลายแบบ",
        "Everything" to "ทุกอย่าง",
        "Information" to "ข้อมูล",
        "Gameplay" to "ระบบการเล่น",
        "Visual" to "ภาพกราฟิก",
        "Audio" to "เสียง",
        "Music" to "ดนตรี",
        "with" to "พร้อม",
        "and" to "และ",
        "for" to "สำหรับ",
        "from" to "จาก",
        "into" to "เป็น",
        "in the game" to "ในเกม",
        "in-game" to "ในเกม",
        "to your game" to "เข้าสู่เกมของคุณ",
        "your farm" to "ฟาร์มของคุณ",
        "the game" to "ตัวเกม",
    )

    private val compiledRules: List<PhraseRule> = phraseDefinitions
        .sortedByDescending { it.first.length }
        .map { (en, th) ->
            val escaped = Regex.escape(en)
            val useWordBounds = en.all { it.isLetterOrDigit() || it == ' ' || it == '-' }
            val regex = if (useWordBounds) {
                Regex("""\b$escaped\b""", RegexOption.IGNORE_CASE)
            } else {
                Regex(escaped, RegexOption.IGNORE_CASE)
            }
            PhraseRule(regex, th)
        }

    private val categoryMap: Map<String, String> = mapOf(
        "gameplay" to "ระบบเกม",
        "visuals and graphics" to "กราฟิกและภาพ",
        "graphics" to "กราฟิก",
        "ui" to "หน้าต่างผู้ใช้ (UI)",
        "user interface" to "หน้าต่างผู้ใช้ (UI)",
        "characters" to "ตัวละคร",
        "portraits" to "ภาพตัวละคร",
        "npc" to "ตัวละคร NPC",
        "buildings" to "สิ่งปลูกสร้าง",
        "maps" to "แผนที่",
        "expansions" to "ส่วนเสริมขยายโลก",
        "foraging and farming" to "เกษตรและหาของป่า",
        "farming" to "ฟาร์มและเกษตร",
        "farm" to "ฟาร์ม",
        "livestock and animals" to "ปศุสัตว์และสัตว์เลี้ยง",
        "fishing" to "การตกปลา",
        "crafting" to "การคราฟต์",
        "cooking" to "การทำอาหาร",
        "items" to "ไอเทม",
        "clothing" to "เสื้อผ้าและแต่งตัว",
        "furniture" to "เฟอร์นิเจอร์",
        "interiors" to "ตกแต่งภายใน",
        "audio" to "เสียงและเพลง",
        "dialogue" to "บทสนทนา",
        "events" to "อีเวนต์และเนื้อเรื่อง",
        "cheats" to "มอดโกง",
        "utilities" to "เครื่องมือช่วยเล่น",
        "modding tools" to "เครื่องมือทำมอด",
        "framework" to "เฟรมเวิร์ก",
        "translations" to "แปลภาษา",
        "miscellaneous" to "เบ็ดเตล็ด",
        "stardew valley" to "Stardew Valley",
    )

    fun isMostlyThai(text: String): Boolean {
        if (text.isBlank()) return false
        val thaiChars = thaiScriptRegex.findAll(text).count()
        val latinChars = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        return thaiChars > 0 && thaiChars >= latinChars / 2
    }

    fun translateModSummary(original: String): ModTranslationResult {
        val trimmed = original.trim()
        if (trimmed.isEmpty()) {
            return ModTranslationResult(
                translatedText = "ไม่มีคำอธิบายเพิ่มเติมจากผู้พัฒนามอด",
                isAlreadyThai = false,
                translatedPhraseCount = 0,
            )
        }
        if (isMostlyThai(trimmed)) {
            return ModTranslationResult(
                translatedText = trimmed,
                isAlreadyThai = true,
                translatedPhraseCount = 0,
            )
        }

        var working = trimmed
        var matchesCount = 0
        for (rule in compiledRules) {
            if (rule.pattern.containsMatchIn(working)) {
                matchesCount++
                working = rule.pattern.replace(working, rule.thai)
            }
        }
        val cleaned = working
            .replace(Regex("""[ \t]{2,}"""), " ")
            .replace(Regex("""\s+([,.;:!?])"""), "$1")
            .trim()

        return ModTranslationResult(
            translatedText = cleaned,
            isAlreadyThai = false,
            translatedPhraseCount = matchesCount,
        )
    }

    fun translateCategoryName(categoryName: String, isThai: Boolean): String {
        val trimmed = categoryName.trim()
        if (!isThai || trimmed.isBlank() || isMostlyThai(trimmed)) return trimmed
        return categoryMap[trimmed.lowercase()] ?: trimmed
    }

    fun translatePreservingOriginal(original: String): String {
        val result = translateModSummary(original)
        return if (result.isAlreadyThai) {
            result.translatedText
        } else {
            "[คำแปลเบื้องต้นโดยไม่แก้ไขต้นฉบับ]\n${result.translatedText}"
        }
    }
}

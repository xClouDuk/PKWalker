package com.pkwalker.shared.catalog

import com.pkwalker.shared.model.CompanionGender
import kotlin.random.Random

/**
 * Deterministic species gender ratio, dimorphism note, and form/variation catalog
 * covering #1..#1025 (Vivillon patterns, Flabebe/Floette/Florges flowers, Alcremie
 * creams/swirls, Unown, regional variants, seasonal/aspect forms, and gender notes).
 */
object FormAndGenderCatalog {

    private val genderlessDexIds: Set<Int> = setOf(
        81, 82, 100, 101, 120, 121, 132, 137, 144, 145, 146, 150, 151,
        201, 233, 243, 244, 245, 249, 250, 251, 292,
        337, 338, 343, 344, 374, 375, 376, 377, 378, 379, 382, 383, 384, 385, 386,
        436, 437, 462, 474, 479, 480, 481, 482, 483, 484, 486, 487, 489, 490, 491, 492, 493, 494,
        599, 600, 601, 615, 622, 623, 638, 639, 640, 643, 644, 646, 647, 649,
        703, 716, 717, 718, 719, 720, 721, 772, 773, 774, 781, 785, 786, 787, 788, 789, 790, 791, 792,
        793, 794, 795, 796, 797, 798, 799, 800, 801, 802, 803, 804, 805, 806, 807, 808, 809,
        854, 855, 870, 880, 881, 882, 883, 888, 889, 890, 893, 894, 895, 896, 897, 898,
        924, 925, 984, 985, 986, 987, 988, 989, 990, 991, 992, 993, 994, 995,
        999, 1000, 1001, 1002, 1003, 1004, 1007, 1008, 1009, 1010, 1012, 1013, 1020, 1021, 1022, 1023, 1024, 1025
    )

    private val femaleOnlyDexIds: Set<Int> = setOf(
        29, 30, 31, 113, 115, 124, 238, 241, 242, 314, 380,
        413, 416, 440, 478, 488, 548, 549, 629, 630, 669, 670, 671,
        758, 761, 762, 763, 856, 857, 858, 868, 869, 957, 958, 959, 1017
    )

    private val maleOnlyDexIds: Set<Int> = setOf(
        32, 33, 34, 106, 107, 128, 236, 237, 313, 381,
        414, 475, 538, 539, 627, 628, 641, 642, 645,
        859, 860, 861, 1014, 1015, 1016
    )

    private val maleSkewed875DexIds: Set<Int> = setOf(
        1, 2, 3, 4, 5, 6, 7, 8, 9, 133, 134, 135, 136, 138, 139, 140, 141, 142, 143,
        152, 153, 154, 155, 156, 157, 158, 159, 160, 175, 176, 196, 197,
        252, 253, 254, 255, 256, 257, 258, 259, 260,
        387, 388, 389, 390, 391, 392, 393, 394, 395, 408, 409, 410, 411, 448, 468, 470, 471,
        495, 496, 497, 498, 499, 500, 501, 502, 503, 564, 565, 566, 567, 570, 571,
        650, 651, 652, 653, 654, 655, 656, 657, 658, 696, 697, 698, 699, 700,
        722, 723, 724, 725, 726, 727, 728, 729, 730,
        810, 811, 812, 813, 814, 815, 816, 817, 818,
        906, 907, 908, 909, 910, 911, 912, 913, 914
    )

    private val genderDifferences: Map<Int, Pair<String, String>> = mapOf(
        3 to ("Smooth flower petal atop head bulb" to "Center seed emerging from flower petal"),
        12 to ("Plain all-white lower hindwings" to "Dark spots on lower hindwings"),
        19 to ("Longer whiskers" to "Shorter whiskers"),
        20 to ("Longer whiskers" to "Shorter whiskers"),
        25 to ("Notched lightning-bolt tail tip" to "Rounded heart-shaped tail tip"),
        26 to ("Pointed tail tip" to "Blunt rounded tail tip"),
        41 to ("Larger fangs" to "Smaller fangs"),
        42 to ("Larger fangs" to "Smaller fangs"),
        44 to ("Many small flower spots" to "Single large spot per petal"),
        45 to ("Smaller petal spots" to "Larger petal spots"),
        64 to ("Longer mustache whiskers" to "Shorter mustache whiskers"),
        65 to ("Long mustache whiskers" to "Shorter mustache whiskers"),
        84 to ("Black necks" to "Tan necks"),
        85 to ("Black necks" to "Tan necks"),
        97 to ("Shorter neck fluff" to "Thicker neck ruff"),
        111 to ("Larger head horn" to "Smaller head horn"),
        112 to ("Larger drill horn" to "Smaller drill horn"),
        118 to ("Shorter forehead horn" to "Smaller forehead horn"),
        119 to ("Larger forehead horn" to "Smaller forehead horn"),
        123 to ("Shorter abdomen segment" to "Larger lower abdomen"),
        129 to ("Golden-yellow barbels" to "White barbels"),
        130 to ("Deep blue barbels" to "White barbels"),
        133 to ("Zig-zag cream tail collar" to "Flower-shaped cream tail tip"),
        154 to ("Longer antennae" to "Shorter antennae"),
        178 to ("Three body stripes" to "Two body stripes"),
        185 to ("Larger green head branch" to "Smaller green head branch"),
        186 to ("Larger cheek swirls" to "Smaller cheek swirls"),
        190 to ("Shorter head tuft" to "Longer head tuft"),
        194 to ("Double gill branches" to "Single gill branch"),
        195 to ("Larger dorsal fin" to "Smaller dorsal fin"),
        198 to ("Tall hat crest" to "Flatter hat crest"),
        202 to ("Plain blue mouth" to "Red lipstick-like markings on mouth"),
        203 to ("More yellow front patterning" to "More dark brown rear patterning"),
        207 to ("Larger stinger barb" to "Smaller stinger barb"),
        208 to ("Two pairs of outer jaw teeth" to "One pair of outer jaw teeth"),
        212 to ("Smaller abdomen" to "Larger rounded abdomen"),
        214 to ("Straight cross-tipped horn" to "Heart-shaped horn tip"),
        215 to ("Longer left ear feather" to "Shorter left ear feather"),
        217 to ("Shorter shoulder fur" to "Longer shoulder fur"),
        221 to ("Longer tusks" to "Shorter tusks"),
        224 to ("Larger tentacle suction cups" to "Smaller tentacle suction cups"),
        229 to ("Longer curved horns" to "Shorter curved horns"),
        232 to ("Longer tusks" to "Shorter tusks"),
        255 to ("Single black tail speck" to "Plain unmarked rear feathers"),
        267 to ("Larger red forewing spots" to "Smaller red forewing spots"),
        269 to ("Larger wing spots" to "Smaller wing spots"),
        272 to ("Thicker chest stripes" to "Thinner chest stripes"),
        274 to ("Larger leaf crest" to "Smaller leaf crest"),
        275 to ("Larger leaf fans" to "Smaller leaf fans"),
        307 to ("Ears sit higher on head" to "Ears sit lower on head"),
        308 to ("Larger head crest bulb" to "Smaller head crest bulb"),
        315 to ("Shorter body leaf" to "Longer body leaf"),
        316 to ("Longer head feather" to "Shorter head feather"),
        317 to ("Longer mustache whiskers" to "Shorter mustache whiskers"),
        322 to ("Smaller back hump" to "Larger back hump"),
        323 to ("Smaller volcano craters" to "Larger volcano craters"),
        332 to ("Single big chest diamond" to "Row of small chest diamonds"),
        350 to ("Shorter coral-red hair fins" to "Longer flowing hair fins"),
        369 to ("Larger jaw guard crest" to "Smaller jaw guard crest"),
        396 to ("Larger white forehead spot" to "Smaller white forehead spot"),
        397 to ("Larger white forehead patch" to "Smaller white forehead patch"),
        398 to ("Larger white forehead mark" to "Smaller white forehead mark"),
        399 to ("Five rounded tail puffs" to "Three rounded tail puffs"),
        400 to ("Fuller facial mask" to "Smaller facial mask"),
        401 to ("Smaller neck collar" to "Larger neck collar"),
        402 to ("Longer sweeping mustache" to "Shorter mustache"),
        403 to ("Blue hind feet" to "Cream hind feet"),
        404 to ("Longer mane" to "Shorter mane"),
        405 to ("Fuller spiky mane" to "Smaller spiky mane"),
        407 to ("Shorter floral cape" to "Longer floral cape"),
        415 to ("Plain orange forehead" to "Red mark on lower honeycomb face"),
        417 to ("Tapered blue head stripe" to "Shorter blue head stripe"),
        418 to ("Two white back spots" to "Single white back spot"),
        419 to ("Two white back spots" to "Single white back spot"),
        424 to ("Shorter tail tufts" to "Longer twin tail tufts"),
        443 to ("Notched dorsal fin" to "Smooth dorsal fin"),
        444 to ("Notched dorsal fin" to "Smooth dorsal fin"),
        445 to ("Notched scythe dorsal fin" to "Smooth dorsal fin"),
        449 to ("Sand-gold body coloration" to "Olive-brown body coloration"),
        450 to ("Sand-brown hide" to "Slate-black hide"),
        453 to ("Higher chest bandage markings" to "Lower chest bandage markings"),
        454 to ("Larger throat sac" to "Smaller throat sac"),
        456 to ("Smaller lower tail fins" to "Larger lower tail fins"),
        457 to ("Shorter pectoral fins" to "Longer flowing pectoral fins"),
        459 to ("Brown lower belly stripes" to "White lower belly stripes"),
        460 to ("Shorter chest fur" to "Longer chest fur"),
        461 to ("Longer ear feathers" to "Shorter ear feathers"),
        464 to ("Larger rocky back plates" to "Smaller back plates"),
        465 to ("Arms covered further down in vines" to "Arms with more magenta tips"),
        473 to ("Longer twin ice tusks" to "Shorter twin ice tusks"),
        521 to ("Pink ruffled mask & sweeping crest" to "Brown speckled plumage without mask"),
        592 to ("Blue aquatic coloration & crown collar" to "Rose-pink coloration & wavy collar"),
        593 to ("Blue plumed crown & scowling mustache" to "Pink bubbly crown & fluffy collar"),
        668 to ("Full blazing crimson-gold mane" to "Long flowing cream-tipped ponytail"),
        678 to ("Blue coat with white neck crest" to "White coat with blue twin-tail mane"),
        876 to ("Drooping ears & defensive focus" to "Upward ears & supportive aura"),
        902 to ("Crimson soul-flame stripes" to "White misty spectral stripes"),
        916 to ("Dark charcoal hide with gold-lidded eyes" to "Warm taupe hide with pale tear marks")
    )

    private val formsCatalog: Map<Int, List<String>> = mapOf(
        19 to listOf("Standard Form", "Alolan Variant"),
        20 to listOf("Standard Form", "Alolan Variant"),
        26 to listOf("Standard Form", "Alolan Variant"),
        27 to listOf("Standard Form", "Alolan Variant"),
        28 to listOf("Standard Form", "Alolan Variant"),
        37 to listOf("Standard Form", "Alolan Variant"),
        38 to listOf("Standard Form", "Alolan Variant"),
        50 to listOf("Standard Form", "Alolan Variant"),
        51 to listOf("Standard Form", "Alolan Variant"),
        52 to listOf("Standard Form", "Alolan Variant", "Galarian Variant"),
        53 to listOf("Standard Form", "Alolan Variant"),
        58 to listOf("Standard Form", "Hisuian Variant"),
        59 to listOf("Standard Form", "Hisuian Variant"),
        74 to listOf("Standard Form", "Alolan Variant"),
        75 to listOf("Standard Form", "Alolan Variant"),
        76 to listOf("Standard Form", "Alolan Variant"),
        77 to listOf("Standard Form", "Galarian Variant"),
        78 to listOf("Standard Form", "Galarian Variant"),
        79 to listOf("Standard Form", "Galarian Variant"),
        80 to listOf("Standard Form", "Galarian Variant"),
        83 to listOf("Standard Form", "Galarian Variant"),
        88 to listOf("Standard Form", "Alolan Variant"),
        89 to listOf("Standard Form", "Alolan Variant"),
        100 to listOf("Standard Form", "Hisuian Variant"),
        101 to listOf("Standard Form", "Hisuian Variant"),
        103 to listOf("Standard Form", "Alolan Variant"),
        105 to listOf("Standard Form", "Alolan Variant"),
        110 to listOf("Standard Form", "Galarian Variant"),
        122 to listOf("Standard Form", "Galarian Variant"),
        128 to listOf("Standard Form", "Paldean Combat Breed", "Paldean Blaze Breed", "Paldean Aqua Breed"),
        144 to listOf("Standard Form", "Galarian Variant"),
        145 to listOf("Standard Form", "Galarian Variant"),
        146 to listOf("Standard Form", "Galarian Variant"),
        194 to listOf("Standard Form", "Paldean Variant"),
        199 to listOf("Standard Form", "Galarian Variant"),
        201 to (('A'..'Z').map { "Glyph $it" } + listOf("Glyph !", "Glyph ?")),
        211 to listOf("Standard Form", "Hisuian Variant"),
        215 to listOf("Standard Form", "Hisuian Variant"),
        222 to listOf("Standard Form", "Galarian Variant"),
        263 to listOf("Standard Form", "Galarian Variant"),
        264 to listOf("Standard Form", "Galarian Variant"),
        351 to listOf("Normal Form", "Sunny Form", "Rainy Form", "Snowy Form"),
        386 to listOf("Normal Form", "Attack Forme", "Defense Forme", "Speed Forme"),
        412 to listOf("Plant Cloak", "Sandy Cloak", "Trash Cloak"),
        413 to listOf("Plant Cloak", "Sandy Cloak", "Trash Cloak"),
        422 to listOf("West Sea", "East Sea"),
        423 to listOf("West Sea", "East Sea"),
        479 to listOf("Core Form", "Heat Form", "Wash Form", "Frost Form", "Fan Form", "Mow Form"),
        487 to listOf("Altered Forme", "Origin Forme"),
        492 to listOf("Land Forme", "Sky Forme"),
        550 to listOf("Red-Striped", "Blue-Striped", "White-Striped"),
        554 to listOf("Standard Form", "Galarian Variant"),
        555 to listOf("Standard Mode", "Zen Mode", "Galarian Variant"),
        562 to listOf("Standard Form", "Galarian Variant"),
        570 to listOf("Standard Form", "Hisuian Variant"),
        571 to listOf("Standard Form", "Hisuian Variant"),
        585 to listOf("Spring Form", "Summer Form", "Autumn Form", "Winter Form"),
        586 to listOf("Spring Form", "Summer Form", "Autumn Form", "Winter Form"),
        618 to listOf("Standard Form", "Galarian Variant"),
        641 to listOf("Incarnate Forme", "Therian Forme"),
        642 to listOf("Incarnate Forme", "Therian Forme"),
        645 to listOf("Incarnate Forme", "Therian Forme"),
        646 to listOf("Standard Form", "White Overdrive", "Black Overdrive"),
        647 to listOf("Ordinary Form", "Resolute Form"),
        648 to listOf("Aria Forme", "Pirouette Forme"),
        666 to listOf(
            "Icy Snow Pattern", "Polar Pattern", "Tundra Pattern", "Continental Pattern",
            "Garden Pattern", "Elegant Pattern", "Meadow Pattern", "Modern Pattern",
            "Marine Pattern", "Archipelago Pattern", "High Plains Pattern", "Sandstorm Pattern",
            "River Pattern", "Monsoon Pattern", "Savanna Pattern", "Sun Pattern",
            "Ocean Pattern", "Jungle Pattern", "Fancy Pattern", "Celebration Pattern"
        ),
        669 to listOf("Red Flower", "Yellow Flower", "Orange Flower", "Blue Flower", "White Flower"),
        670 to listOf("Red Flower", "Yellow Flower", "Orange Flower", "Blue Flower", "White Flower", "Eternal Flower"),
        671 to listOf("Red Flower", "Yellow Flower", "Orange Flower", "Blue Flower", "White Flower"),
        676 to listOf(
            "Natural Trim", "Heart Trim", "Star Trim", "Diamond Trim",
            "Debutante Trim", "Matron Trim", "Dandy Trim", "La Reine Trim", "Kabuki Trim", "Pharaoh Trim"
        ),
        710 to listOf("Average Size", "Small Size", "Large Size", "Super Size"),
        711 to listOf("Average Size", "Small Size", "Large Size", "Super Size"),
        741 to listOf("Baile Style", "Pom-Pom Style", "Pa'u Style", "Sensu Style"),
        745 to listOf("Midday Form", "Midnight Form", "Dusk Form"),
        774 to listOf(
            "Red Core", "Orange Core", "Yellow Core", "Green Core",
            "Blue Core", "Indigo Core", "Violet Core"
        ),
        849 to listOf("Amped Form", "Low Key Form"),
        854 to listOf("Phony Form", "Antique Form"),
        855 to listOf("Phony Form", "Antique Form"),
        869 to listOf(
            "Vanilla Cream", "Ruby Cream", "Matcha Cream", "Mint Cream", "Lemon Cream",
            "Salted Cream", "Ruby Swirl", "Caramel Swirl", "Rainbow Swirl"
        ),
        892 to listOf("Single Strike Style", "Rapid Strike Style"),
        905 to listOf("Incarnate Forme", "Therian Forme"),
        925 to listOf("Family of Four", "Family of Three"),
        931 to listOf("Green Plumage", "Blue Plumage", "Yellow Plumage", "White Plumage"),
        978 to listOf("Curly Form", "Droopy Form", "Stretchy Form"),
        999 to listOf("Chest Form", "Roaming Form"),
        1012 to listOf("Counterfeit Form", "Artisan Form"),
        1013 to listOf("Unremarkable Form", "Masterpiece Form"),
        1017 to listOf("Teal Mask", "Wellspring Mask", "Hearthflame Mask", "Cornerstone Mask")
    )

    fun genderForSpecies(dexId: Int, rng: Random = Random.Default): CompanionGender = when (dexId) {
        in genderlessDexIds -> CompanionGender.GENDERLESS
        in femaleOnlyDexIds -> CompanionGender.FEMALE
        in maleOnlyDexIds -> CompanionGender.MALE
        in maleSkewed875DexIds -> if (rng.nextInt(8) == 0) CompanionGender.FEMALE else CompanionGender.MALE
        else -> if (rng.nextBoolean()) CompanionGender.MALE else CompanionGender.FEMALE
    }

    fun genderDifferenceNote(dexId: Int, gender: CompanionGender): String? {
        val pair = genderDifferences[dexId] ?: return null
        return when (gender) {
            CompanionGender.MALE -> "♂ Trait: ${pair.first}"
            CompanionGender.FEMALE -> "♀ Trait: ${pair.second}"
            else -> null
        }
    }

    fun formsForSpecies(dexId: Int): List<String> = formsCatalog[dexId].orEmpty()

    fun formNameFor(dexId: Int, formId: Int): String? {
        val forms = formsCatalog[dexId] ?: return if (formId > 0) "Variant #$formId" else null
        return forms.getOrNull(formId) ?: if (formId > 0) "Variant #$formId" else forms.firstOrNull()
    }

    fun randomFormFor(dexId: Int, rng: Random = Random.Default): Pair<Int, String?> {
        val forms = formsCatalog[dexId] ?: return 0 to null
        // Regional variants default strongly to index 0 unless a specific form is rolled/parsed.
        val isMostlyRegional = forms.firstOrNull() == "Standard Form"
        val picked = if (isMostlyRegional) 0 else rng.nextInt(forms.size)
        return picked to forms[picked]
    }

    fun parseFormSuffix(dexId: Int, suffix: String): Pair<Int, String?> {
        val forms = formsCatalog[dexId] ?: return 0 to suffix.takeIf { it.isNotBlank() }
        val norm = suffix.trim().lowercase()
        val matchedIndex = forms.indexOfFirst { form ->
            val f = form.lowercase()
            f == norm || f.startsWith(norm) || norm in f ||
                (norm == "alola" && "alolan" in f) ||
                (norm == "galar" && "galarian" in f) ||
                (norm == "hisui" && "hisuian" in f) ||
                (norm == "paldea" && "paldean" in f) ||
                (norm == "poke-ball" || norm == "pokeball") && "celebration" in f
        }
        return if (matchedIndex >= 0) {
            matchedIndex to forms[matchedIndex]
        } else {
            0 to forms.firstOrNull()
        }
    }
}

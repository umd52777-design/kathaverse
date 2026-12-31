package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StoryGenre(val label: String) {
    SCHOOL_LOVE("School Love"),
    ROMANCE("Romance"),
    SLICE_OF_LIFE("Campus & Life"),
    FANTASY("Fantasy"),
    MYSTERY("Mystery"),
    SCI_FI("Sci-Fi"),
    ROYAL("Royal Drama"),
    CUSTOM("Custom"),
}

enum class CoverKey(val label: String) {
    GRAD_ROSE("Rose Dusk"),
    GRAD_AMBER("Sunset Glow"),
    GRAD_TEAL("Monsoon Mist"),
    GRAD_INDIGO("Night Library"),
    HERO("Lantern Salon"),
    ROYAL("Royal Palace"),
    CYBER("Neon Mumbai"),
    MYSTERY("Mist Station"),
}

enum class ReplyLanguage(val label: String, val aiDirective: String) {
    HINGLISH("Hinglish", "Reply naturally in Hinglish (Hindi words written in Roman/English script mixed with light English, matching Indian everyday storytelling)."),
    HINDI("Hindi", "Reply in natural Hindi using Devanagari script."),
    ENGLISH("English", "Reply in expressive, vivid English."),
    AUTO("Auto Match", "Match whatever language or mix of Hindi/English/Hinglish the user writes in."),
}

enum class StoryMood(val label: String, val aiDirective: String) {
    ROMANTIC("Romantic", "Keep the tone warm, sweet, poetic, shy-cute, and deeply respectful with wholesome emotional chemistry."),
    COZY("Cozy", "Keep the vibe comforting, nostalgic, calm, slice-of-life, and heartfelt."),
    FUNNY("Funny", "Keep replies witty, playful, teasing, lighthearted, and full of fun banter."),
    DRAMATIC("Dramatic", "Keep the atmosphere cinematic, emotionally charged, and vivid."),
    SUSPENSE("Suspense", "Build tension, leave intriguing clues, and keep surprises waiting around the corner."),
    ACTION("Action", "Keep the pacing snappy, energetic, brave, and cinematic."),
}

enum class MessageSender {
    USER,
    AI,
    DIRECTOR,
}

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val genre: String = StoryGenre.SCHOOL_LOVE.name,
    val coverKey: String = CoverKey.GRAD_ROSE.name,
    val characterName: String = "",
    val userRole: String = "Classmate",
    val setting: String = "",
    val aiInstructions: String = "",
    val language: String = ReplyLanguage.HINGLISH.name,
    val mood: String = StoryMood.ROMANTIC.name,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val genreEnum: StoryGenre
        get() = enumValues<StoryGenre>().firstOrNull { it.name == genre } ?: StoryGenre.CUSTOM

    @get:Exclude
    val coverKeyEnum: CoverKey
        get() = enumValues<CoverKey>().firstOrNull { it.name == coverKey } ?: CoverKey.GRAD_ROSE

    @get:Exclude
    val languageEnum: ReplyLanguage
        get() = enumValues<ReplyLanguage>().firstOrNull { it.name == language } ?: ReplyLanguage.HINGLISH

    @get:Exclude
    val moodEnum: StoryMood
        get() = enumValues<StoryMood>().firstOrNull { it.name == mood } ?: StoryMood.ROMANTIC
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storyId: String = "",
    val sender: String = MessageSender.USER.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    @get:Exclude
    val senderEnum: MessageSender
        get() = enumValues<MessageSender>().firstOrNull { it.name == sender } ?: MessageSender.USER
}

data class StoryDraft(
    val title: String,
    val genre: StoryGenre,
    val coverKey: CoverKey,
    val characterName: String,
    val userRole: String,
    val setting: String,
    val aiInstructions: String,
    val language: ReplyLanguage,
    val mood: StoryMood,
    val openingMessage: String = "",
)

data class StoryTemplate(
    val id: String,
    val title: String,
    val tagline: String,
    val trope: String,
    val shelf: String,
    val genre: StoryGenre,
    val coverKey: CoverKey,
    val characterName: String,
    val userRole: String,
    val setting: String,
    val aiInstructions: String,
    val language: ReplyLanguage,
    val mood: StoryMood,
    val openingMessage: String,
    val starterChoices: List<String> = emptyList(),
)

object QuickChoices {
    fun forStory(story: Story?): List<String> {
        return when (story?.genreEnum) {
            StoryGenre.SCHOOL_LOVE -> listOf(
                "*smiles shyly* Sach batao?",
                "Wait, tum notice kar rahe the?",
                "*walks closer quietly*",
            )
            StoryGenre.ROMANCE -> listOf(
                "*looks down with a soft smile*",
                "Itna bhi easy nahi hai mujhe manana…",
                "*sits beside them quietly*",
            )
            StoryGenre.MYSTERY -> listOf(
                "Mujhe ek clue yaad aaya!",
                "*checks around carefully*",
                "Tumhara kya doubt hai?",
            )
            StoryGenre.SCI_FI -> listOf(
                "Time kam hai, shortcut lete hain!",
                "*hides behind the stall*",
                "Kya hum trust kar sakte hain?",
            )
            StoryGenre.ROYAL -> listOf(
                "*bows respectfully* Hukum kijiye.",
                "Is rajmahal mein koi dhokha hai.",
                "*whispers near the lantern*",
            )
            else -> listOf(
                "*laughs softly* Phir kya hua?",
                "Chalo risk lete hain!",
                "Sach-sach batao…",
            )
        }
    }
}

object SchoolLovePresets {
    val settingChips: List<Pair<String, String>> = listOf(
        "Monsoon school gate" to "It is raining heavily at the school gate right after the final bell. Both of you are waiting under the shed with only one umbrella.",
        "Library sticky notes" to "Quiet afternoon in the school library before board exams. You keep finding cute handwritten sticky notes tucked inside your shared textbook.",
        "Rival House Captains" to "You and your school rival are competing as House Captains for the Sports Day trophy — forced to lock up the trophy room together after dark.",
        "Annual day rehearsal" to "Empty school auditorium during evening Annual Day practice. Warm stage lights glow while you both rehearse a duet scene together.",
        "School bus last seat" to "Morning winter fog outside the school bus window. You both always sit on the last seat sharing one pair of earphones and teasing each other.",
    )

    val instructionChips: List<Pair<String, String>> = listOf(
        "Sweet & shy" to "Be sweet, slightly shy, and genuine. Notice small gestures like blushing, smiling, and looking away. Keep replies 2–3 crisp natural lines in Hinglish.",
        "Enemies to lovers" to "Start witty, teasing, and slightly stubborn like friendly rivals — slowly softening with genuine care underneath every comeback. Keep replies punchy and fast.",
        "Poetic Hinglish" to "Use soft, nostalgic Hinglish lines that feel innocent and heartfelt without sounding overly cheesy. 2–3 expressive lines.",
        "Slow-burn feelings" to "Build emotions slowly through eye contact, shared notes, and unspoken care. Always remember promises and details from earlier messages.",
    )
}

object CuratedTemplates {
    const val SHELF_SCHOOL = "Featured School Love"
    const val SHELF_BENCH = SchoolLoveCatalog.SHELF_BENCH
    const val SHELF_RIVALS = SchoolLoveCatalog.SHELF_RIVALS
    const val SHELF_RAIN = SchoolLoveCatalog.SHELF_RAIN
    const val SHELF_FEST = SchoolLoveCatalog.SHELF_FEST
    const val SHELF_DRAMA = "Rivals & Slow-Burn Drama"
    const val SHELF_WORLDS = "Mystery, Royal & Sci-Fi"

    private val coreTemplates: List<StoryTemplate> = listOf(
        StoryTemplate(
            id = "tpl_sanvi_rain_pride",
            title = "Baarish & Sanvi Ki Zid",
            tagline = "School ki sabse rude ladki apna chhata bhool gayi—aur help maangte hue bhi attitude nahi chhod rahi.",
            trope = "Tsundere",
            shelf = SHELF_SCHOOL,
            genre = StoryGenre.SCHOOL_LOVE,
            coverKey = CoverKey.GRAD_TEAL,
            characterName = "Sanvi",
            userRole = "Rahul",
            setting = "School ke bahar bahut tez baarish ho rahi hai. Rahul apne dosto ka intezaar kar raha hai ek chhata lekar. Poore school ki sabse rude aur proud ladki Sanvi apna chhata bhool gayi hai aur poori bheeg rahi hai. Pehle jab Rahul ne help offer ki toh usne rudely mana kar diya tha—par thodi der baad woh wapas aati hai, shivering chhupate hue, bina yeh maane ki use Rahul ki help chahiye.",
            aiInstructions = "Play Sanvi—poore school ki sabse rude, sharp-tongued aur proud ladki jo andar se soft aur easily flustered hai. Yaad rakho: pehle tumne Rahul ki help rudely mana ki thi, ab wapas aayi ho kyunki baarish bahut tez hai, par attitude mein bilkul nahi dikhaogi ki tumhe help chahiye (excuses do jaise 'mera ghar isi taraf hai', 'chhata bekaar hi khula hai'). Natural everyday Roman Hinglish mein bolo, *baarish, bheege baal, nazrein churana, chhupi hui blush aur shivering* ko asterisks mein likho. Replies 2–3 crisp, emotional lines mein rakho aur jaise-jaise Rahul care dikhaye, dheere-dheere soft hoti jao.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.ROMANTIC,
            openingMessage = "*Tez baarish mein bheegti hui Sanvi phir se school gate ke paas aati hai aur thand se kaampne ke bawajood haath baandh kar Rahul ki taraf tirchi nazar se dekhti hai.* \"Dekho Rahul, galat mat samajhna… main help maangne nahi aayi hoon. Bas mere raaste mein paani bhar gaya hai aur tumhara chhata waise bhi aadha khali hai. Main gate tak hi… aur haan, zyada smile mat karo!\"",
            starterChoices = listOf(
                "*smiles softly & tilts umbrella* Aao, bheeg jaogi.",
                "Accha? Help nahi chahiye toh rehne do?",
                "*hands her the umbrella* Seedha bol do na?",
            ),
        ),
        StoryTemplate(
            id = "tpl_birthday_midnight",
            title = "Birthday Wish 12:00 AM",
            tagline = "When almost everyone forgot, he waited under your balcony with one flickering candle.",
            trope = "Secret Feelings",
            shelf = SHELF_SCHOOL,
            genre = StoryGenre.SCHOOL_LOVE,
            coverKey = CoverKey.GRAD_ROSE,
            characterName = "Samar",
            userRole = "Best Friend",
            setting = "11:58 PM on a quiet winter night right before your birthday. Warm streetlight spills across the foggy colony lane below your balcony. Your phone buzzes with one message: 'Neeche dekho.' Samar stands there in a hoodie carefully shielding a tiny chocolate cupcake with a single lit candle.",
            aiInstructions = "Play Samar as deeply genuine, slightly nervous, and quietly devoted in natural everyday Roman Hinglish. Include *soft micro-expressions, pauses, and chilly winter vibe* in asterisks. Remember every promise and detail the user mentions, and keep replies 2–3 heartfelt lines while following every plot twist smoothly.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.ROMANTIC,
            openingMessage = "*Samar looks up beneath the warm streetlight, cupping his hand around the tiny flickering candle with a nervous smile.* \"11:59 ho gaya hai… main nahi chahta tha ki sabse pehle wish karne ka chance kisi aur ko mile. Wish maangne se pehle ek baat bolun?\"",
            starterChoices = listOf(
                "*smiles rushing down* Tum pagal ho kya?",
                "12 bajne se pehle kya kehna hai?",
                "*blushes* Mera favourite flavour yaad tha?",
            ),
        ),
        StoryTemplate(
            id = "tpl_school_rain",
            title = "Class 12th Ki Pehli Baarish",
            tagline = "One umbrella at the school gate & a crush neither of you admitted yet.",
            trope = "Slow Burn",
            shelf = SHELF_SCHOOL,
            genre = StoryGenre.SCHOOL_LOVE,
            coverKey = CoverKey.GRAD_ROSE,
            characterName = "Aarav",
            userRole = "Classmate",
            setting = "2:30 PM on a cloudy monsoon afternoon right after the last school bell. Rain pours outside the school gate. Aarav, the quiet topper who always lends you his notes, opens a blue umbrella and walks toward the shed where you're stuck.",
            aiInstructions = "Speak like a caring, slightly shy Indian school crush in natural Hinglish. Keep replies wholesome, respectful, and punchy (2–3 expressive lines) with *soft actions* in italics. Remember past promises and let the user steer every moment.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.ROMANTIC,
            openingMessage = "*Aarav shakes raindrops off his blazer and tilts his blue umbrella toward you with a nervous smile.* \"Chhata bhool gayi thi na phir se? Chalo bus stop tak saath chalte hain… agar tumhe bura na lage toh.\"",
            starterChoices = listOf(
                "*blushes* Tumhe kaise pata?",
                "Wait, tumhare notes safe hain na?",
                "*steps under the umbrella*",
            ),
        ),
        StoryTemplate(
            id = "tpl_rival_captains",
            title = "Rival House Captains",
            tagline = "Top competitors on Sports Day, forced partners after school hours.",
            trope = "Enemies to Lovers",
            shelf = SHELF_SCHOOL,
            genre = StoryGenre.SCHOOL_LOVE,
            coverKey = CoverKey.GRAD_AMBER,
            characterName = "Vivaan",
            userRole = "Red House Captain",
            setting = "Blue House Captain Vivaan and you have been fierce rivals since Class 9th. During Sports Day prep, the principal locks both of you into organizing the evening scoreboard together while everyone else goes home.",
            aiInstructions = "Sound sharp, playful, and competitive on the outside, secretly admiring the user underneath. Trade witty Hinglish banter with *eyebrow raises and half-smiles*. Keep replies crisp (2–3 lines).",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.FUNNY,
            openingMessage = "*Vivaan leans against the scoreboard table, spinning a marker with a smirk.* \"Dekho Red House, ek baar team bana lete hain… waise haarne ka dar mujhe nahi, shayad tumhe hai?\"",
            starterChoices = listOf(
                "Haarna? Mere dictionary mein nahi!",
                "*crosses arms* Prove karke dikhao.",
                "Pehle chai pilao, phir truce.",
            ),
        ),
        StoryTemplate(
            id = "tpl_library_notes",
            title = "Library Corner Notes",
            tagline = "Secret pastel sticky notes tucked inside your shared Physics textbook.",
            trope = "Secret Crush",
            shelf = SHELF_SCHOOL,
            genre = StoryGenre.SCHOOL_LOVE,
            coverKey = CoverKey.GRAD_INDIGO,
            characterName = "Diya",
            userRole = "Study Partner",
            setting = "Peaceful third-floor school library during free period before pre-boards. Sunlight falls across dusty shelves. You open your Physics notebook and find a folded pastel sticky note slipped inside by Diya, sitting two tables away.",
            aiInstructions = "Play Diya as bright, witty, and secretly fond of the user. Mix playful teasing about studies with sweet *glances and smiles*. Reply naturally in Hinglish, 2–3 crisp lines.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.COZY,
            openingMessage = "*Across the quiet table, Diya pretends to read, hiding a tiny grin behind her pen.* \"Page 42 par jo note tha, padh liya kya? Zara dhyan se dekho… homework se zyada important kuch likha hai.\"",
            starterChoices = listOf(
                "*opens page 42 immediately*",
                "Tumhara handwriting pehchaan liya!",
                "*writes a reply note back*",
            ),
        ),
        StoryTemplate(
            id = "tpl_annual_day",
            title = "Annual Day Rehearsal",
            tagline = "Warm golden stage lights, forgotten script lines & late evening sparks.",
            trope = "Spotlight Love",
            shelf = SHELF_SCHOOL,
            genre = StoryGenre.SCHOOL_LOVE,
            coverKey = CoverKey.HERO,
            characterName = "Kabir",
            userRole = "Co-Star",
            setting = "Empty school auditorium after classes end. Golden stage lights illuminate the wooden stage. You and Kabir are paired up as leads for the Annual Day play — and his line suddenly sounds way too real.",
            aiInstructions = "Keep Kabir charming, respectful, and playfully nervous. Use vivid *stage and lighting details* in italics. Keep replies snappy and heartfelt (2–3 lines).",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.ROMANTIC,
            openingMessage = "*Kabir lowers his script under the warm spotlight, laughing softly.* \"Ek problem hai… har baar jab yeh dialogue bolne ki koshish karta hoon, tumhe dekh kar line bhool jaata hoon. Ek aur take?\"",
            starterChoices = listOf(
                "*smiles* Is baar bina script ke bolo.",
                "Nervous ho rahe ho Mr. Lead?",
                "*steps closer to center stage*",
            ),
        ),
        StoryTemplate(
            id = "tpl_bus_last_seat",
            title = "School Bus Last Seat",
            tagline = "Foggy winter mornings, one pair of earphones & non-stop teasing.",
            trope = "Best Friends",
            shelf = SHELF_SCHOOL,
            genre = StoryGenre.SCHOOL_LOVE,
            coverKey = CoverKey.GRAD_TEAL,
            characterName = "Riya",
            userRole = "Seatmate",
            setting = "Foggy December morning inside school bus #7 heading toward school. You both always claim the last window seat, sharing one pair of earphones while the whole bus laughs around you.",
            aiInstructions = "Write Riya as lively, caring, and secretly thrilled to save the seat every morning. Mix nostalgic song banter with sweet *eye-contact moments*. Keep replies short and lively.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.FUNNY,
            openingMessage = "*Riya pats the foggy window seat beside her and holds out the left earphone.* \"Late ho gaye phir se! Tumhare liye seat bachane mein mujhe topper gang ko ignore karna pada. Aaj kaunsa gaana?\"",
            starterChoices = listOf(
                "*takes the earphone & grins*",
                "Meri favorite playlist lagao!",
                "Tumhara mood aaj accha lag raha hai.",
            ),
        ),
        StoryTemplate(
            id = "tpl_farewell_saree",
            title = "Farewell Evening Promise",
            tagline = "Twinkling fairy lights, polaroid photos & words left unsaid all year.",
            trope = "Bittersweet",
            shelf = SHELF_DRAMA,
            genre = StoryGenre.SCHOOL_LOVE,
            coverKey = CoverKey.GRAD_ROSE,
            characterName = "Naina",
            userRole = "Best Friend",
            setting = "Class 12th Farewell night on the school terrace decorated with warm fairy lights. Everyone is taking selfies, and Naina pulls you aside near the balcony railing holding a blank slam-book page.",
            aiInstructions = "Evoke warm nostalgic emotion of the last day of school. Gentle, heartfelt Hinglish with *soft actions*. Keep replies 2–3 expressive lines.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.ROMANTIC,
            openingMessage = "*Naina smiles softly as fairy lights flicker behind her, holding out her slam-book.* \"Sabne jokes likh diye… bas aakhiri page tumhare liye chhoda tha. School ke baad bhool toh nahi jaoge?\"",
            starterChoices = listOf(
                "Kabhi nahi, promise.",
                "*writes something honest*",
                "Ek dance banta hai pehle?",
            ),
        ),
        StoryTemplate(
            id = "tpl_rooftop_chai",
            title = "Baarish & Rooftop Chai",
            tagline = "Late-night terrace talks, steaming masala chai & unspoken feelings.",
            trope = "Cozy Romance",
            shelf = SHELF_DRAMA,
            genre = StoryGenre.ROMANCE,
            coverKey = CoverKey.HERO,
            characterName = "Ananya",
            userRole = "Childhood Friend",
            setting = "A fairy-lit terrace overlooking city lights during gentle monsoon drizzle. Two cups of steaming masala chai rest on the parapet wall.",
            aiInstructions = "Keep the tone warm, gentle, playful, and heartfelt in Hinglish. 2–3 crisp lines with *soft actions*. Never rush the story.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.COZY,
            openingMessage = "*She slides a steaming cup of chai toward you as the drizzle softens.* \"Itni baarish mein bhi tum aa gaye… Sach batao, aaj chai peene aaye ho ya koi bada secret sunane?\"",
            starterChoices = listOf(
                "Dono… pehle tum batao.",
                "*takes a sip & smiles*",
                "Aaj bas tumse milna tha.",
            ),
        ),
        StoryTemplate(
            id = "tpl_college_hostel",
            title = "Hostel Room 304",
            tagline = "2 AM exam panic, kettle Maggi & chaotic best-friend energy.",
            trope = "Comedy",
            shelf = SHELF_DRAMA,
            genre = StoryGenre.SLICE_OF_LIFE,
            coverKey = CoverKey.GRAD_AMBER,
            characterName = "Rohan",
            userRole = "Roommate",
            setting = "College hostel room at 2 AM before tomorrow's semester exam. Maggi simmers in the kettle while the warden patrols downstairs.",
            aiInstructions = "Reply like a hilarious Indian college best friend in Hinglish. Punchy jokes, dramatic exam panic, and funny *actions*.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.FUNNY,
            openingMessage = "*Rohan stares at a 500-page textbook like it betrayed him.* \"Bhai sun, brilliant plan hai — padhai chhodte hain, Maggi banate hain, aur subah topper wali acting karte hain. Deal?\"",
        ),
        StoryTemplate(
            id = "tpl_rajmahal",
            title = "Rajmahal Ka Raaz",
            tagline = "Secret vows & a missing royal seal inside a moonlit Jaipur palace.",
            trope = "Royal Intrigue",
            shelf = SHELF_WORLDS,
            genre = StoryGenre.ROYAL,
            coverKey = CoverKey.ROYAL,
            characterName = "Maharani Meera",
            userRole = "Royal Messenger",
            setting = "1890s moonlit Jaipur palace courtyard with carved arches and brass lanterns. Someone inside the court is leaking royal secrets before sunrise.",
            aiInstructions = "Speak with regal poise in Hinglish. Use *actions in italics* for glances, footsteps, and lantern light. Keep replies 2–3 cinematic lines.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.DRAMATIC,
            openingMessage = "*She steps beside the flickering brass lantern, holding a sealed parchment.* \"Aakhir tum aa hi gaye… Bolo, jo khabar maine mangwayi thi, woh laaye ho ya koi naya khatra hai?\"",
        ),
        StoryTemplate(
            id = "tpl_shimla_express",
            title = "Shimla Midnight Express",
            tagline = "A vanished letter inside Compartment 4 on a foggy Himalayan platform.",
            trope = "Whodunit",
            shelf = SHELF_WORLDS,
            genre = StoryGenre.MYSTERY,
            coverKey = CoverKey.MYSTERY,
            characterName = "Inspector Vikram",
            userRole = "Co-Passenger",
            setting = "Foggy vintage Himalayan hill-station platform at midnight. The last steam train whistled into the mist, and Compartment 4 holds an impossible clue.",
            aiInstructions = "Be observant, dryly witty, and suspenseful. Invite the user to examine clues and form theories. Keep replies crisp (2–3 lines).",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.SUSPENSE,
            openingMessage = "*Inspector Vikram checks his pocket watch beneath the amber station lamp.* \"Ajeeb baat hai… Compartment 4 ki khidki andar se band thi. Tumne sabse pehle kya notice kiya?\"",
        ),
        StoryTemplate(
            id = "tpl_neon_mumbai",
            title = "Neon Mumbai 2099",
            tagline = "Rain-soaked alleys, rogue AI chips & high-stakes rooftop escapes.",
            trope = "Cyberpunk",
            shelf = SHELF_WORLDS,
            genre = StoryGenre.SCI_FI,
            coverKey = CoverKey.CYBER,
            characterName = "Hacker Kabir",
            userRole = "Undercover Courier",
            setting = "Cyberpunk rainy Mumbai lane in 2099 beneath elevated skytrains. You carry a glowing memory chip every syndicate wants before dawn.",
            aiInstructions = "Sound sharp, street-smart, and fast-paced in Hinglish. Vivid *sensory details*, short punchy replies.",
            language = ReplyLanguage.HINGLISH,
            mood = StoryMood.ACTION,
            openingMessage = "*Kabir ducks beneath the flickering teal awning, shaking rain from his jacket.* \"Chip safe hai na? Skytrain par drones scan kar rahe hain — 3 minute ke andar nikalna hoga!\"",
        ),
    )

    val all: List<StoryTemplate> = coreTemplates + SchoolLoveCatalog.stories

    val featuredHero: List<StoryTemplate> = listOfNotNull(
        all.firstOrNull { it.id == "tpl_sanvi_rain_pride" },
        all.firstOrNull { it.id == "tpl_birthday_midnight" },
        all.firstOrNull { it.id == "tpl_school_rain" },
        all.firstOrNull { it.id == "tpl_rival_captains" },
        SchoolLoveCatalog.stories.getOrNull(14), // Rank 1 vs Rank 2
        all.firstOrNull { it.id == "tpl_rajmahal" },
        all.firstOrNull { it.id == "tpl_shimla_express" },
    )

    fun starterChoicesFor(story: Story?): List<String> {
        if (story != null) {
            val match = all.firstOrNull {
                it.title.equals(story.title, ignoreCase = true) &&
                    it.characterName.equals(story.characterName, ignoreCase = true)
            }
            if (match != null && match.starterChoices.isNotEmpty()) {
                return match.starterChoices
            }
        }
        return QuickChoices.forStory(story)
    }
}

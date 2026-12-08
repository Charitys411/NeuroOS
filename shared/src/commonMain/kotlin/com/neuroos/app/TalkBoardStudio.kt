package com.neuroos.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

enum class TalkMotionType {
    Wave,   // Gentle hand-raise / wave rock (like Help, Hi, Can I have)
    Bounce, // Playful gentle hop (Goldfish Crackers, Chips, Play, Yes)
    Steam,  // Warm rising steam curves + gentle float (Hot Noodles, Mac & Cheese)
    Pulse,  // Calm rhythmic breathing scale (Break, Tired, Calm, Hurt, Hug)
    Ripple, // Expanding ripple ring (Water, Bathroom, Too Loud, Stop)
    Tilt    // Curious gentle head-tilt wobble (Ask a Question, What/Where/When/Why)
}

data class TalkCategorySpec(
    val id: String,
    val label: String,
    val badge: String,
    val accentHex: Long,
    val helperHint: String
)

data class TalkQuestionTopic(
    val id: String,
    val label: String,
    val badge: String,
    val spokenSuffix: String
)

object TalkBoardCatalog {
    const val CAT_QUICK = "quick"
    const val CAT_FOOD = "food"
    const val CAT_QUESTIONS = "questions"
    const val CAT_SENSORY = "sensory"
    const val CAT_PLAY = "play"
    const val CAT_PEOPLE = "people"
    const val CAT_PLACES = "places"

    val categories: List<TalkCategorySpec> = listOf(
        TalkCategorySpec(CAT_QUICK, "Quick Core", "⚡", 0xFF00E5FF, "Urgent needs, Help, Yes/No & Breaks"),
        TalkCategorySpec(CAT_FOOD, "Food & Snacks", "🧀", 0xFFFF9800, "Top 10 kid & family food and drink asks"),
        TalkCategorySpec(CAT_QUESTIONS, "Ask a Question", "❓", 0xFFA855F7, "Help parents & caregivers know what you're asking"),
        TalkCategorySpec(CAT_SENSORY, "Feelings & Body", "💛", 0xFF38BDF8, "Emotions, pain, loud noises & sensory comfort"),
        TalkCategorySpec(CAT_PLAY, "Play & Fun", "🎮", 0xFF4ADE80, "Toys, tablet, games, music & outside"),
        TalkCategorySpec(CAT_PEOPLE, "People & Social", "💬", 0xFFFACC15, "Greetings, please/thank you, hugs & space"),
        TalkCategorySpec(CAT_PLACES, "Places & Daily", "🏠", 0xFF60A5FA, "Home, room, school, car, bath & bedtime")
    )

    val questionTopics: List<TalkQuestionTopic> = listOf(
        TalkQuestionTopic("qt_food", "About Food / Snack", "🧀", "about food or a snack"),
        TalkQuestionTopic("qt_schedule", "About What's Next", "⏰", "about what we are doing next"),
        TalkQuestionTopic("qt_play", "About Play / Screen", "🎮", "about playing or screen time"),
        TalkQuestionTopic("qt_go", "About Going Somewhere", "🚗", "about where we are going"),
        TalkQuestionTopic("qt_person", "About Someone", "👋", "about a person"),
        TalkQuestionTopic("qt_body", "About How I Feel", "💛", "about how I am feeling")
    )

    val quickCoreCards: List<TalkCard> = listOf(
        TalkCard("qc_help", "I Need Help", "🙋", "I need help, please!", CAT_QUICK, motion = TalkMotionType.Wave, spokenPhrase = "I need help, please!"),
        TalkCard("qc_question", "Ask a Question", "❓", "I have a question!", CAT_QUICK, motion = TalkMotionType.Tilt, spokenPhrase = "Wait, I have a question!", opensQuestions = true),
        TalkCard("qc_yes", "Yes", "✅", "Yes!", CAT_QUICK, motion = TalkMotionType.Bounce, spokenPhrase = "Yes, please!"),
        TalkCard("qc_no", "No", "✖️", "No, thank you.", CAT_QUICK, motion = TalkMotionType.Ripple, spokenPhrase = "No, thank you."),
        TalkCard("qc_stop", "Stop", "🛑", "Stop, please!", CAT_QUICK, motion = TalkMotionType.Ripple, spokenPhrase = "Please stop!"),
        TalkCard("qc_more", "More Please", "➕", "More, please!", CAT_QUICK, motion = TalkMotionType.Bounce, spokenPhrase = "Can I have more, please?"),
        TalkCard("qc_done", "All Done", "🏁", "I am all done.", CAT_QUICK, motion = TalkMotionType.Wave, spokenPhrase = "I am all done!"),
        TalkCard("qc_wait", "Wait a Minute", "✋", "Wait a minute, please.", CAT_QUICK, motion = TalkMotionType.Wave, spokenPhrase = "Hold on, wait a minute please."),
        TalkCard("qc_bathroom", "Bathroom", "🚽", "I need the bathroom.", CAT_QUICK, motion = TalkMotionType.Ripple, spokenPhrase = "I need to use the bathroom."),
        TalkCard("qc_break", "Need a Break", "⏸️", "I need a break.", CAT_QUICK, motion = TalkMotionType.Pulse, spokenPhrase = "I need a quiet break, please.")
    )

    /**
     * Research-backed Top 10+ Kid & Family AAC Food/Snack Asks,
     * prioritizing favorite crunchy/warm comfort foods (Goldfish crackers,
     * Chips, Mac and Cheese, Hot Noodles) alongside core hydration & meal asks.
     */
    val topFoodCards: List<TalkCard> = listOf(
        TalkCard("fd_goldfish", "Goldfish Crackers", "🐟", "Gold-fish crack-ers", CAT_FOOD, motion = TalkMotionType.Bounce, spokenPhrase = "Can I have Goldfish crackers, please?"),
        TalkCard("fd_chips", "Chips", "🥔", "Ch-ips", CAT_FOOD, motion = TalkMotionType.Bounce, spokenPhrase = "Can I have some chips, please?"),
        TalkCard("fd_mac", "Mac and Cheese", "🧀", "Mac and Cheese", CAT_FOOD, motion = TalkMotionType.Steam, spokenPhrase = "Can I have Mac and Cheese, please?"),
        TalkCard("fd_noodles", "Hot Noodles", "🍜", "Hot Noo-dles", CAT_FOOD, motion = TalkMotionType.Steam, spokenPhrase = "Can I have hot noodles, please?"),
        TalkCard("fd_water", "Water", "💧", "Wah-ter", CAT_FOOD, motion = TalkMotionType.Ripple, spokenPhrase = "Can I have water, please?"),
        TalkCard("fd_juice_milk", "Juice or Milk", "🧃", "Juice or Milk", CAT_FOOD, motion = TalkMotionType.Ripple, spokenPhrase = "Can I have juice or milk, please?"),
        TalkCard("fd_nuggets", "Chicken Nuggets", "🍗", "Chik-en Nug-gets", CAT_FOOD, motion = TalkMotionType.Steam, spokenPhrase = "Can I have chicken nuggets, please?"),
        TalkCard("fd_fruit", "Fruit / Apple", "🍎", "Fru-it", CAT_FOOD, motion = TalkMotionType.Bounce, spokenPhrase = "Can I have some fruit, please?"),
        TalkCard("fd_pizza", "Pizza", "🍕", "Peet-za", CAT_FOOD, motion = TalkMotionType.Steam, spokenPhrase = "Can I have pizza, please?"),
        TalkCard("fd_crackers", "Crackers / Pretzels", "🥨", "Crack-ers", CAT_FOOD, motion = TalkMotionType.Bounce, spokenPhrase = "Can I have crackers or pretzels, please?"),
        TalkCard("fd_yogurt", "Yogurt / Pouch", "🥣", "Yo-gurt", CAT_FOOD, motion = TalkMotionType.Pulse, spokenPhrase = "Can I have yogurt or applesauce, please?"),
        TalkCard("fd_treat", "Cookie / Treat", "🍪", "Coo-kie", CAT_FOOD, motion = TalkMotionType.Bounce, spokenPhrase = "Can I have a cookie or treat, please?"),
        TalkCard("fd_hungry", "I'm Hungry", "🍽️", "I am hun-gry", CAT_FOOD, motion = TalkMotionType.Pulse, spokenPhrase = "I am hungry. Can we eat soon?"),
        TalkCard("fd_thirsty", "I'm Thirsty", "🥤", "I am thirs-ty", CAT_FOOD, motion = TalkMotionType.Ripple, spokenPhrase = "I am thirsty. Can I have a drink?")
    )

    /**
     * Drill-down Question Helper cards so parents & caregivers can immediately
     * tell what a child or non-verbal communicator is trying to ask.
     */
    val askQuestionCards: List<TalkCard> = listOf(
        TalkCard("q_next", "What's Next?", "⏭️", "What is next?", CAT_QUESTIONS, motion = TalkMotionType.Tilt, spokenPhrase = "What are we doing next?"),
        TalkCard("q_when", "When Are We Going?", "🕒", "When are we going?", CAT_QUESTIONS, motion = TalkMotionType.Tilt, spokenPhrase = "When are we going?"),
        TalkCard("q_how_long", "How Much Longer?", "⏳", "How much longer?", CAT_QUESTIONS, motion = TalkMotionType.Pulse, spokenPhrase = "How much longer until we are done?"),
        TalkCard("q_where", "Where Is It?", "🔎", "Where is it?", CAT_QUESTIONS, motion = TalkMotionType.Tilt, spokenPhrase = "Where is it? Can you help me find it?"),
        TalkCard("q_can_i_have", "Can I Have This?", "🙋", "Can I have this?", CAT_QUESTIONS, motion = TalkMotionType.Wave, spokenPhrase = "Can I have this, please?"),
        TalkCard("q_go_home", "Can We Go Home?", "🏠", "Can we go home?", CAT_QUESTIONS, motion = TalkMotionType.Wave, spokenPhrase = "Can we go home soon?"),
        TalkCard("q_who", "Who Is Coming?", "👀", "Who is coming?", CAT_QUESTIONS, motion = TalkMotionType.Tilt, spokenPhrase = "Who is coming with us or visiting?"),
        TalkCard("q_why", "Why Is That?", "💭", "Why is that?", CAT_QUESTIONS, motion = TalkMotionType.Tilt, spokenPhrase = "Why is that happening? Can you explain?"),
        TalkCard("q_show_me", "Can You Show Me?", "👆", "Show me how", CAT_QUESTIONS, motion = TalkMotionType.Wave, spokenPhrase = "Can you show me how to do it?"),
        TalkCard("q_can_play", "Can I Play?", "🎮", "Can I play?", CAT_QUESTIONS, motion = TalkMotionType.Bounce, spokenPhrase = "Can I play or use my tablet now?"),
        TalkCard("q_is_okay", "Is It Okay If I...?", "🤝", "Is it okay?", CAT_QUESTIONS, motion = TalkMotionType.Wave, spokenPhrase = "Is it okay if I do this?"),
        TalkCard("q_break", "Can We Take a Break?", "🌿", "Can we pause?", CAT_QUESTIONS, motion = TalkMotionType.Pulse, spokenPhrase = "Can we pause and take a break?")
    )

    val sensoryFeelingsCards: List<TalkCard> = listOf(
        TalkCard("sf_happy", "Happy", "😊", "Hap-pee", CAT_SENSORY, motion = TalkMotionType.Bounce, spokenPhrase = "I feel happy!"),
        TalkCard("sf_sad", "Sad", "😢", "Sa-d", CAT_SENSORY, motion = TalkMotionType.Pulse, spokenPhrase = "I feel sad right now."),
        TalkCard("sf_mad", "Frustrated / Mad", "😡", "Frus-tray-ted", CAT_SENSORY, motion = TalkMotionType.Ripple, spokenPhrase = "I am feeling frustrated."),
        TalkCard("sf_overwhelmed", "Overwhelmed", "😰", "Over-whelmed", CAT_SENSORY, motion = TalkMotionType.Pulse, spokenPhrase = "I feel overwhelmed. Please slow down."),
        TalkCard("sf_loud", "Too Loud", "🔊", "Too loud!", CAT_SENSORY, motion = TalkMotionType.Ripple, spokenPhrase = "It is too loud in here!"),
        TalkCard("sf_bright", "Too Bright", "☀️", "Too bright!", CAT_SENSORY, motion = TalkMotionType.Ripple, spokenPhrase = "The lights are too bright."),
        TalkCard("sf_headphones", "Need Headphones", "🎧", "Head-phones", CAT_SENSORY, motion = TalkMotionType.Wave, spokenPhrase = "Can I have my headphones, please?"),
        TalkCard("sf_quiet", "Quiet Space", "🚪", "Quiet space", CAT_SENSORY, motion = TalkMotionType.Pulse, spokenPhrase = "I need a quiet space right now."),
        TalkCard("sf_hurt", "Hurt / Pain", "🩹", "It hurts", CAT_SENSORY, motion = TalkMotionType.Pulse, spokenPhrase = "Something hurts. Can you check?"),
        TalkCard("sf_tummy", "Tummy Hurts", "🤒", "Tummy hurts", CAT_SENSORY, motion = TalkMotionType.Pulse, spokenPhrase = "My tummy hurts."),
        TalkCard("sf_tired", "Tired / Low Battery", "🔋", "Low energy", CAT_SENSORY, motion = TalkMotionType.Pulse, spokenPhrase = "I am tired and have low energy."),
        TalkCard("sf_temp", "Too Hot / Cold", "🌡️", "Hot or cold", CAT_SENSORY, motion = TalkMotionType.Steam, spokenPhrase = "I am too hot or too cold.")
    )

    val playFunCards: List<TalkCard> = listOf(
        TalkCard("pl_play", "Play Time", "🧸", "Play time!", CAT_PLAY, motion = TalkMotionType.Bounce, spokenPhrase = "Can we have play time?"),
        TalkCard("pl_tablet", "Tablet / Screen", "📱", "Tab-let", CAT_PLAY, motion = TalkMotionType.Bounce, spokenPhrase = "Can I have tablet time, please?"),
        TalkCard("pl_tv", "Watch a Show", "📺", "Watch TV", CAT_PLAY, motion = TalkMotionType.Bounce, spokenPhrase = "Can we watch a show?"),
        TalkCard("pl_games", "Video Games", "🎮", "Games", CAT_PLAY, motion = TalkMotionType.Bounce, spokenPhrase = "Can I play video games?"),
        TalkCard("pl_music", "Music", "🎵", "Mu-sic", CAT_PLAY, motion = TalkMotionType.Wave, spokenPhrase = "Can we listen to music?"),
        TalkCard("pl_draw", "Draw / Craft", "🎨", "Draw", CAT_PLAY, motion = TalkMotionType.Wave, spokenPhrase = "I want to draw or make art!"),
        TalkCard("pl_outside", "Go Outside", "🌳", "Out-side", CAT_PLAY, motion = TalkMotionType.Bounce, spokenPhrase = "Can we go outside to play?"),
        TalkCard("pl_book", "Read a Book", "📖", "Read book", CAT_PLAY, motion = TalkMotionType.Pulse, spokenPhrase = "Will you read a book with me?"),
        TalkCard("pl_my_turn", "My Turn", "🙋", "My turn", CAT_PLAY, motion = TalkMotionType.Wave, spokenPhrase = "Is it my turn next?"),
        TalkCard("pl_with_me", "Play With Me", "🤝", "Play with me", CAT_PLAY, motion = TalkMotionType.Wave, spokenPhrase = "Will you play with me?")
    )

    val peopleSocialCards: List<TalkCard> = listOf(
        TalkCard("ps_hi", "Hi / Hello", "👋", "Hel-lo!", CAT_PEOPLE, motion = TalkMotionType.Wave, spokenPhrase = "Hi! Hello!"),
        TalkCard("ps_bye", "Bye-Bye", "👋", "Bye-bye!", CAT_PEOPLE, motion = TalkMotionType.Wave, spokenPhrase = "Bye-bye! See you later!"),
        TalkCard("ps_please", "Please", "🙏", "Please", CAT_PEOPLE, motion = TalkMotionType.Wave, spokenPhrase = "Please."),
        TalkCard("ps_thanks", "Thank You", "🌟", "Thank you!", CAT_PEOPLE, motion = TalkMotionType.Bounce, spokenPhrase = "Thank you so much!"),
        TalkCard("ps_sorry", "I'm Sorry", "💙", "Sor-ry", CAT_PEOPLE, motion = TalkMotionType.Pulse, spokenPhrase = "I am sorry."),
        TalkCard("ps_hug", "Hug Please", "🫂", "Hug please", CAT_PEOPLE, motion = TalkMotionType.Pulse, spokenPhrase = "Can I have a hug, please?"),
        TalkCard("ps_love", "I Love You", "❤️", "I love you", CAT_PEOPLE, motion = TalkMotionType.Pulse, spokenPhrase = "I love you!"),
        TalkCard("ps_space", "Space Please", "🛡️", "Need space", CAT_PEOPLE, motion = TalkMotionType.Ripple, spokenPhrase = "Please give me a little space."),
        TalkCard("ps_text", "Text / Type Instead", "💬", "Text instead", CAT_PEOPLE, motion = TalkMotionType.Wave, spokenPhrase = "Can we text or type instead of talking out loud?"),
        TalkCard("ps_listen", "Look / Listen", "👀", "Look at this!", CAT_PEOPLE, motion = TalkMotionType.Wave, spokenPhrase = "Hey, look at this! I want to show you.")
    )

    val placesDailyCards: List<TalkCard> = listOf(
        TalkCard("pd_home", "Go Home", "🏠", "Home", CAT_PLACES, motion = TalkMotionType.Pulse, spokenPhrase = "I want to go home."),
        TalkCard("pd_room", "My Room", "🛏️", "My room", CAT_PLACES, motion = TalkMotionType.Pulse, spokenPhrase = "I want to go to my room."),
        TalkCard("pd_school", "School / Class", "🎒", "School", CAT_PLACES, motion = TalkMotionType.Wave, spokenPhrase = "I have something about school."),
        TalkCard("pd_car", "Car Ride", "🚗", "Car ride", CAT_PLACES, motion = TalkMotionType.Bounce, spokenPhrase = "Are we going in the car?"),
        TalkCard("pd_park", "Park", "🛝", "Park", CAT_PLACES, motion = TalkMotionType.Bounce, spokenPhrase = "Can we go to the park?"),
        TalkCard("pd_store", "Store / Errands", "🛒", "Store", CAT_PLACES, motion = TalkMotionType.Wave, spokenPhrase = "Are we going to the store?"),
        TalkCard("pd_teeth", "Brush Teeth", "🪥", "Brush teeth", CAT_PLACES, motion = TalkMotionType.Wave, spokenPhrase = "Time to brush teeth."),
        TalkCard("pd_bath", "Bath / Shower", "🛁", "Bath time", CAT_PLACES, motion = TalkMotionType.Steam, spokenPhrase = "I need a bath or shower."),
        TalkCard("pd_clothes", "Change Clothes", "👕", "Clothes", CAT_PLACES, motion = TalkMotionType.Wave, spokenPhrase = "I want to change my clothes. These feel uncomfortable."),
        TalkCard("pd_bed", "Ready for Bed", "🌙", "Bedtime", CAT_PLACES, motion = TalkMotionType.Pulse, spokenPhrase = "I am ready for bed.")
    )

    fun cardsForCategory(categoryId: String, mode: AppThemeMode): List<TalkCard> = when (categoryId) {
        CAT_QUICK -> {
            if (mode == AppThemeMode.Work) {
                quickCoreCards + listOf(
                    TalkCard("w_email", "Email / Slack Instead", "💬", "Email instead", CAT_QUICK, motion = TalkMotionType.Wave, spokenPhrase = "Please email or message me instead."),
                    TalkCard("w_coffee", "Coffee / Water Reset", "☕", "Coffee reset", CAT_QUICK, motion = TalkMotionType.Steam, spokenPhrase = "Taking a quick coffee and water reset.")
                )
            } else quickCoreCards
        }
        CAT_FOOD -> topFoodCards
        CAT_QUESTIONS -> askQuestionCards
        CAT_SENSORY -> sensoryFeelingsCards
        CAT_PLAY -> playFunCards
        CAT_PEOPLE -> peopleSocialCards
        CAT_PLACES -> placesDailyCards
        else -> allCards(mode)
    }

    fun allCards(mode: AppThemeMode): List<TalkCard> =
        cardsForCategory(CAT_QUICK, mode) +
            topFoodCards +
            askQuestionCards +
            sensoryFeelingsCards +
            playFunCards +
            peopleSocialCards +
            placesDailyCards

    fun categoryAccent(categoryId: String): Color {
        val hex = categories.firstOrNull { it.id == categoryId }?.accentHex ?: 0xFF00E5FF
        return Color(hex)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnhancedCommunicationBoardScreen(
    profile: NeuroProfile,
    speak: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(TalkBoardCatalog.CAT_FOOD) }
    var showQuestionHelper by remember { mutableStateOf(false) }
    var selectedQuestionTopic by remember { mutableStateOf<TalkQuestionTopic?>(null) }
    var sentenceCards by remember { mutableStateOf(listOf<TalkCard>()) }
    var motionEnabled by remember { mutableStateOf(true) }
    var instantSpeak by remember { mutableStateOf(true) }
    var lastSpokenText by remember { mutableStateOf<String?>(null) }

    val categoryTitle = when (profile.themeMode) {
        AppThemeMode.Kids -> "Kids Tactile Talk Board (AAC)"
        AppThemeMode.Teens -> "Expressive Talk Board (AAC)"
        AppThemeMode.Work -> "Non-Verbal & Focus Talk Board"
        else -> "Tactile Communication Board (AAC)"
    }

    val activeSpec = remember(selectedCategory) {
        TalkBoardCatalog.categories.firstOrNull { it.id == selectedCategory }
            ?: TalkBoardCatalog.categories.first()
    }
    val visibleCards = remember(selectedCategory, profile.themeMode) {
        TalkBoardCatalog.cardsForCategory(selectedCategory, profile.themeMode)
    }

    fun triggerCard(card: TalkCard) {
        val phrase = card.spokenPhrase.ifBlank { card.word }
        val topicSuffix = if (card.category == TalkBoardCatalog.CAT_QUESTIONS && selectedQuestionTopic != null) {
            " (${selectedQuestionTopic!!.spokenSuffix})"
        } else ""
        val spokenOut = if (topicSuffix.isNotBlank()) {
            "$phrase It is ${selectedQuestionTopic!!.spokenSuffix}."
        } else phrase

        if (card.opensQuestions) {
            showQuestionHelper = true
            selectedCategory = TalkBoardCatalog.CAT_QUESTIONS
        }
        sentenceCards = (sentenceCards + card).takeLast(6)
        lastSpokenText = spokenOut
        if (instantSpeak) {
            speak(spokenOut)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        // Header + Sensory-Safe Motion & Instant Speak Toggles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionTitle(categoryTitle)
                Text(
                    text = "Tap any animated card to speak or build a sentence — 100% unlocked & offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = motionEnabled,
                    onClick = { motionEnabled = !motionEnabled },
                    label = { Text(if (motionEnabled) "Motion: On" else "Motion: Still", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                )
                FilterChip(
                    selected = instantSpeak,
                    onClick = { instantSpeak = !instantSpeak },
                    label = { Text(if (instantSpeak) "Speak: Instant" else "Build Only", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                )
            }
        }

        // Featured 2-Card Priority Bar: I NEED HELP (Waving Motion) + ASK A QUESTION (Opens Caregiver Helper!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val helpCard = TalkBoardCatalog.quickCoreCards[0]

            FeaturedMotionActionBanner(
                modifier = Modifier.weight(1f),
                title = "I Need Help!",
                subtitle = "Waves to get attention right away",
                emoji = "🙋",
                motion = TalkMotionType.Wave,
                accentColor = Color(0xFFFF6B6B),
                motionEnabled = motionEnabled,
                onClick = { triggerCard(helpCard) }
            )
            FeaturedMotionActionBanner(
                modifier = Modifier.weight(1f),
                title = if (showQuestionHelper) "Question Helper Open" else "Ask a Question →",
                subtitle = "Opens follow-up buttons for parents & caregivers",
                emoji = "❓",
                motion = TalkMotionType.Tilt,
                accentColor = Color(0xFFA855F7),
                motionEnabled = motionEnabled,
                onClick = {
                    showQuestionHelper = !showQuestionHelper
                    if (showQuestionHelper) {
                        selectedCategory = TalkBoardCatalog.CAT_QUESTIONS
                        lastSpokenText = "Wait, I have a question!"
                        if (instantSpeak) speak("Wait, I have a question!")
                    }
                }
            )
        }

        // Sentence Builder Bar
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (sentenceCards.isEmpty()) "Message Strip — tap cards below to speak or combine"
                        else sentenceCards.joinToString("  •  ") { "${it.emoji} ${it.word}" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = sentenceCards.isNotEmpty(),
                            onClick = {
                                val combined = sentenceCards.joinToString(". ") { it.spokenPhrase.ifBlank { it.word } }
                                lastSpokenText = combined
                                speak(combined)
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Speak All", fontWeight = FontWeight.Black)
                        }
                        if (sentenceCards.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { sentenceCards = sentenceCards.dropLast(1) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Undo")
                            }
                            OutlinedButton(
                                onClick = {
                                    sentenceCards = emptyList()
                                    selectedQuestionTopic = null
                                    lastSpokenText = null
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
                if (!lastSpokenText.isNullOrBlank()) {
                    Text(
                        text = "Spoken: \"$lastSpokenText\"",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Interactive "Ask a Question" Caregiver Helper Panel (expands when Ask a Question is tapped or Questions category is selected)
        AnimatedVisibility(
            visible = showQuestionHelper || selectedCategory == TalkBoardCatalog.CAT_QUESTIONS,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1030)),
                border = BorderStroke(2.dp, Color(0xFFA855F7).copy(alpha = 0.75f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Question Helper — Help Caregivers Understand",
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = Color(0xFFE9D5FF)
                            )
                            Text(
                                text = "Step 1 (Optional): Pick what the question is about. Step 2: Tap any question button below!",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                        if (showQuestionHelper && selectedCategory != TalkBoardCatalog.CAT_QUESTIONS) {
                            OutlinedButton(
                                onClick = { showQuestionHelper = false },
                                border = BorderStroke(1.dp, Color(0xFFA855F7))
                            ) {
                                Text("Hide", color = Color(0xFFE9D5FF))
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TalkBoardCatalog.questionTopics.forEach { topic ->
                            val isSelected = selectedQuestionTopic?.id == topic.id
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedQuestionTopic = if (isSelected) null else topic
                                    if (!isSelected && instantSpeak) {
                                        val msg = "I have a question ${topic.spokenSuffix}."
                                        lastSpokenText = msg
                                        speak(msg)
                                    }
                                },
                                label = {
                                    Text(
                                        "${topic.badge} ${topic.label}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFA855F7),
                                    selectedLabelColor = Color.Black
                                )
                            )
                        }
                    }

                    if (selectedCategory != TalkBoardCatalog.CAT_QUESTIONS) {
                        // Quick preview of top 6 follow-up question cards right inside the panel
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TalkBoardCatalog.askQuestionCards.take(6).forEach { qCard ->
                                TalkBoardMotionCard(
                                    card = qCard,
                                    accentColor = Color(0xFFA855F7),
                                    motionEnabled = motionEnabled,
                                    onClick = { triggerCard(qCard) }
                                )
                            }
                        }
                        Button(
                            onClick = { selectedCategory = TalkBoardCatalog.CAT_QUESTIONS },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA855F7), contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("See All 12 Question Buttons →", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // Category Tabs Across Every Area of Life
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TalkBoardCatalog.categories.forEach { cat ->
                val selected = selectedCategory == cat.id
                val accent = Color(cat.accentHex)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) accent else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(if (selected) 2.dp else 1.dp, accent.copy(alpha = if (selected) 1f else 0.45f)),
                    modifier = Modifier.clickable {
                        selectedCategory = cat.id
                        if (cat.id == TalkBoardCatalog.CAT_QUESTIONS) {
                            showQuestionHelper = true
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(cat.badge, fontSize = 16.sp)
                        Text(
                            text = cat.label,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            color = if (selected) Color(0xFF070B16) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Active Category Subtitle Banner
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(activeSpec.accentHex))
            )
            Text(
                text = "${activeSpec.label}: ${activeSpec.helperHint}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Responsive Grid of Animated Tactile AAC Cards
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            visibleCards.forEach { card ->
                TalkBoardMotionCard(
                    card = card,
                    accentColor = TalkBoardCatalog.categoryAccent(card.category),
                    motionEnabled = motionEnabled,
                    onClick = { triggerCard(card) }
                )
            }
        }
    }
}

@Composable
private fun FeaturedMotionActionBanner(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    emoji: String,
    motion: TalkMotionType,
    accentColor: Color,
    motionEnabled: Boolean,
    onClick: () -> Unit
) {
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(tapped) {
        if (tapped) {
            delay(260)
            tapped = false
        }
    }
    val tapScale by animateFloatAsState(if (tapped) 0.96f else 1f, label = "featuredTap")

    Card(
        modifier = modifier
            .scale(tapScale)
            .clickable {
                tapped = true
                onClick()
            },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.16f)),
        border = BorderStroke(2.dp, accentColor.copy(alpha = 0.85f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedTalkBadge(
                emoji = emoji,
                motion = motion,
                accentColor = accentColor,
                motionEnabled = motionEnabled,
                sizeDp = 50
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun TalkBoardMotionCard(
    card: TalkCard,
    accentColor: Color,
    motionEnabled: Boolean,
    onClick: () -> Unit
) {
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(tapped) {
        if (tapped) {
            delay(280)
            tapped = false
        }
    }
    val tapScale by animateFloatAsState(if (tapped) 1.07f else 1f, label = "cardPop")

    Card(
        modifier = Modifier
            .widthIn(min = 142.dp, max = 164.dp)
            .height(152.dp)
            .scale(tapScale)
            .clickable {
                tapped = true
                onClick()
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (tapped) accentColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (tapped) 8.dp else 3.dp),
        border = BorderStroke(if (tapped) 2.5.dp else 1.5.dp, accentColor.copy(alpha = if (tapped) 1f else 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            AnimatedTalkBadge(
                emoji = card.emoji,
                motion = card.motion,
                accentColor = accentColor,
                motionEnabled = motionEnabled,
                sizeDp = 64
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = card.word,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )
                Text(
                    text = if (card.opensQuestions) "Tap for options →" else card.phonics,
                    fontSize = 10.5.sp,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AnimatedTalkBadge(
    emoji: String,
    motion: TalkMotionType,
    accentColor: Color,
    motionEnabled: Boolean,
    sizeDp: Int
) {
    val phase = if (motionEnabled) {
        val infinite = rememberInfiniteTransition(label = "aacMotion_${motion.name}")
        val value by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (motion) {
                        TalkMotionType.Wave -> 1150
                        TalkMotionType.Bounce -> 1050
                        TalkMotionType.Steam -> 1700
                        TalkMotionType.Pulse -> 1600
                        TalkMotionType.Ripple -> 1500
                        TalkMotionType.Tilt -> 1300
                    },
                    easing = if (motion == TalkMotionType.Ripple || motion == TalkMotionType.Steam) LinearEasing else FastOutSlowInEasing
                ),
                repeatMode = if (motion == TalkMotionType.Ripple || motion == TalkMotionType.Steam) RepeatMode.Restart else RepeatMode.Reverse
            ),
            label = "aacPhase"
        )
        value
    } else {
        0.5f
    }

    val rotationDeg = when {
        !motionEnabled -> 0f
        motion == TalkMotionType.Wave -> -11f + phase * 22f
        motion == TalkMotionType.Tilt -> -8f + phase * 16f
        else -> 0f
    }
    val offsetYDp = when {
        !motionEnabled -> 0f
        motion == TalkMotionType.Bounce -> -5f * phase
        motion == TalkMotionType.Steam -> -3f * phase
        else -> 0f
    }
    val scaleVal = when {
        !motionEnabled -> 1f
        motion == TalkMotionType.Pulse -> 0.94f + 0.12f * phase
        else -> 1f
    }

    Box(
        modifier = Modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        // Subtle vector motion cues drawn behind/around the icon (visible across Web, Desktop & Android!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension * 0.36f
            drawCircle(color = accentColor.copy(alpha = 0.14f), radius = baseR, center = center)

            if (motionEnabled) {
                when (motion) {
                    TalkMotionType.Ripple -> {
                        val rippleR = baseR * (0.85f + 0.55f * phase)
                        val alpha = (1f - phase).coerceIn(0f, 1f) * 0.55f
                        drawCircle(
                            color = accentColor.copy(alpha = alpha),
                            radius = rippleR,
                            center = center,
                            style = Stroke(width = 2.5f)
                        )
                    }
                    TalkMotionType.Wave -> {
                        // Subtle kinetic motion arcs on top-right like raising/waving a hand!
                        val arcAlpha = 0.25f + 0.45f * phase
                        drawArc(
                            color = accentColor.copy(alpha = arcAlpha),
                            startAngle = -65f,
                            sweepAngle = 45f,
                            useCenter = false,
                            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                        )
                    }
                    TalkMotionType.Steam -> {
                        // Gentle rising warm steam wisps for Hot Noodles & Mac and Cheese!
                        val rise = phase * size.height * 0.18f
                        val sAlpha = (1f - phase).coerceIn(0f, 1f) * 0.65f
                        listOf(-0.16f, 0.0f, 0.16f).forEach { dxFrac ->
                            val x = center.x + size.width * dxFrac
                            val yBot = size.height * 0.28f - rise * 0.6f
                            val yTop = size.height * 0.08f - rise
                            val path = Path().apply {
                                moveTo(x, yBot)
                                cubicTo(x - 4f, (yBot + yTop) / 2f, x + 4f, (yBot + yTop) / 2f, x, yTop)
                            }
                            drawPath(
                                path = path,
                                color = accentColor.copy(alpha = sAlpha),
                                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
                            )
                        }
                    }
                    TalkMotionType.Pulse -> {
                        val pulseR = baseR * (0.95f + 0.22f * phase)
                        drawCircle(
                            color = accentColor.copy(alpha = 0.22f * phase),
                            radius = pulseR,
                            center = center,
                            style = Stroke(width = 2f)
                        )
                    }
                    TalkMotionType.Bounce -> {
                        // Soft ground shadow oval that shrinks slightly as the icon hops
                        drawCircle(
                            color = accentColor.copy(alpha = 0.16f * (1f - phase * 0.4f)),
                            radius = baseR * (0.95f - phase * 0.1f),
                            center = Offset(center.x, center.y + 3f)
                        )
                    }
                    TalkMotionType.Tilt -> {
                        // Curious sparkle dots orbiting slightly
                        val dotAlpha = 0.3f + 0.55f * phase
                        drawCircle(accentColor.copy(alpha = dotAlpha), radius = 3f, center = Offset(size.width * 0.82f, size.height * 0.2f))
                        drawCircle(accentColor.copy(alpha = 0.85f - dotAlpha * 0.5f), radius = 2.2f, center = Offset(size.width * 0.18f, size.height * 0.24f))
                    }
                }
            }
        }

        Text(
            text = emoji,
            fontSize = (sizeDp * 0.54f).sp,
            modifier = Modifier
                .offset(y = offsetYDp.dp)
                .rotate(rotationDeg)
                .scale(scaleVal)
        )
    }
}

package com.wishmas.games;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Built-in festive content, versioned with the code and referenced by stable keys from the database.
 * Organizers choose which trivia sets an event uses and can add their own questions (stored per
 * event). Spin outcomes are small festive tasks: never prizes, points or anything of value.
 */
public final class GameCatalog {

    private GameCatalog() {}

    public record TriviaSet(String key, String label, String description) {}

    public record TriviaQuestion(String key, String set, String question, List<String> options, int correctIndex) {}

    public record EmojiPuzzle(String key, String emoji, String hint, String answer, List<String> accepted) {}

    public record Challenge(String key, String title, String description) {}

    public record SpinOutcome(String key, String label, String description) {}

    public record CardTemplate(String key, String label) {}

    public static final String CUSTOM_SET = "CUSTOM";

    public static final List<TriviaSet> TRIVIA_SETS = List.of(
            new TriviaSet("CLASSIC", "Christmas classics", "Traditions, Santa and the story of Christmas"),
            new TriviaSet("MOVIES_MUSIC", "Films and songs", "Festive films, carols and pop hits"),
            new TriviaSet("AROUND_THE_WORLD", "Around the world", "How Christmas is celebrated in other countries"),
            new TriviaSet(CUSTOM_SET, "Your questions", "Questions the organizers wrote for this event"));

    private static TriviaQuestion q(String key, String set, String question, int correct, String... options) {
        return new TriviaQuestion(key, set, question, List.of(options), correct);
    }

    public static final List<TriviaQuestion> TRIVIA = List.of(
            q("classic-01", "CLASSIC", "In which country did the tradition of decorated Christmas trees in homes largely begin?", 0, "Germany", "France", "Italy", "Sweden"),
            q("classic-02", "CLASSIC", "What is the name of the reindeer with the red nose?", 0, "Rudolph", "Dasher", "Comet", "Blitzen"),
            q("classic-03", "CLASSIC", "In “The Twelve Days of Christmas”, what is given on the fifth day?", 1, "Five calling birds", "Five gold rings", "Five French hens", "Five geese a-laying"),
            q("classic-04", "CLASSIC", "Which saint is Santa Claus largely based on?", 2, "Saint Patrick", "Saint Stephen", "Saint Nicholas", "Saint Christopher"),
            q("classic-05", "CLASSIC", "Under which plant do people traditionally kiss at Christmas?", 0, "Mistletoe", "Holly", "Ivy", "Poinsettia"),
            q("classic-06", "CLASSIC", "The poinsettia, a popular Christmas plant, is native to which country?", 3, "Brazil", "Spain", "India", "Mexico"),
            q("classic-07", "CLASSIC", "On which date is Boxing Day?", 1, "24 December", "26 December", "27 December", "1 January"),
            q("classic-08", "CLASSIC", "In Dickens’s “A Christmas Carol”, what is Scrooge’s first name?", 0, "Ebenezer", "Jacob", "Bob", "Fezziwig"),
            q("classic-09", "CLASSIC", "How many spirits does Jacob Marley tell Scrooge will visit him?", 2, "Two", "Four", "Three", "Five"),
            q("classic-10", "CLASSIC", "Which country gives London the Trafalgar Square Christmas tree every year?", 0, "Norway", "Sweden", "Denmark", "Finland"),
            q("classic-11", "CLASSIC", "What colour are the berries of European mistletoe?", 1, "Red", "White", "Black", "Blue"),
            q("classic-12", "CLASSIC", "What is the French log-shaped Christmas cake called?", 0, "Bûche de Noël", "Galette des rois", "Stollen", "Panettone"),

            q("movies-01", "MOVIES_MUSIC", "Who released “All I Want for Christmas Is You” in 1994?", 0, "Mariah Carey", "Whitney Houston", "Celine Dion", "Madonna"),
            q("movies-02", "MOVIES_MUSIC", "In “Home Alone”, what is the name of the boy left behind?", 1, "Buzz", "Kevin", "Fuller", "Harry"),
            q("movies-03", "MOVIES_MUSIC", "Which duo released “Last Christmas”?", 0, "Wham!", "Pet Shop Boys", "Eurythmics", "Tears for Fears"),
            q("movies-04", "MOVIES_MUSIC", "In the film “Elf”, what is Will Ferrell’s character called?", 2, "Bernard", "Walter", "Buddy", "Jovie"),
            q("movies-05", "MOVIES_MUSIC", "In “The Nightmare Before Christmas”, who is the Pumpkin King?", 0, "Jack Skellington", "Oogie Boogie", "Zero", "Lock"),
            q("movies-06", "MOVIES_MUSIC", "Who had the famous 1942 hit “White Christmas”?", 3, "Frank Sinatra", "Dean Martin", "Nat King Cole", "Bing Crosby"),
            q("movies-07", "MOVIES_MUSIC", "In the song, what brings Frosty the Snowman to life?", 0, "An old silk hat", "A magic scarf", "A carrot nose", "A snow globe"),
            q("movies-08", "MOVIES_MUSIC", "What is the name of the Grinch’s dog?", 1, "Rex", "Max", "Spot", "Buddy"),
            q("movies-09", "MOVIES_MUSIC", "Which film has the line “Every time a bell rings, an angel gets his wings”?", 0, "It’s a Wonderful Life", "Miracle on 34th Street", "White Christmas", "Holiday Inn"),
            q("movies-10", "MOVIES_MUSIC", "Where is the train headed in “The Polar Express”?", 2, "The South Pole", "Lapland", "The North Pole", "Toyland"),
            q("movies-11", "MOVIES_MUSIC", "Who wrote “Jingle Bells”, first published as “One Horse Open Sleigh”?", 0, "James Lord Pierpont", "Irving Berlin", "Johnny Marks", "Mel Tormé"),
            q("movies-12", "MOVIES_MUSIC", "In “Love Actually”, which character records “Christmas Is All Around”?", 3, "Jamie", "Harry", "Mark", "Billy Mack"),

            q("world-01", "AROUND_THE_WORLD", "In Icelandic tradition, how many Yule Lads visit children before Christmas?", 0, "13", "12", "9", "7"),
            q("world-02", "AROUND_THE_WORLD", "In which country is fried chicken from KFC a popular Christmas meal?", 1, "South Korea", "Japan", "Philippines", "Brazil"),
            q("world-03", "AROUND_THE_WORLD", "In Italy, who brings children gifts on the eve of Epiphany?", 0, "La Befana", "Krampus", "Baba Yaga", "Ded Moroz"),
            q("world-04", "AROUND_THE_WORLD", "Which horned figure of Alpine folklore warns naughty children?", 2, "Grýla", "Belsnickel", "Krampus", "Olentzero"),
            q("world-05", "AROUND_THE_WORLD", "In Mexico, what are the nine nights of processions before Christmas called?", 0, "Las Posadas", "Día de Reyes", "Nochebuena", "La Piñata"),
            q("world-06", "AROUND_THE_WORLD", "Which country’s town of Gävle is known for a giant straw Yule Goat?", 1, "Norway", "Sweden", "Finland", "Denmark"),
            q("world-07", "AROUND_THE_WORLD", "On which date does the Russian Orthodox Church celebrate Christmas?", 3, "25 December", "6 January", "19 December", "7 January"),
            q("world-08", "AROUND_THE_WORLD", "Which sweet Christmas bread comes from Milan?", 0, "Panettone", "Stollen", "Pandoro", "Kulich"),
            q("world-09", "AROUND_THE_WORLD", "In the Philippines, what is the star-shaped Christmas lantern called?", 2, "Farol", "Sampaguita", "Parol", "Bibingka"),
            q("world-10", "AROUND_THE_WORLD", "In which season does Christmas fall in Australia?", 0, "Summer", "Winter", "Autumn", "Spring"),
            q("world-11", "AROUND_THE_WORLD", "Which German fruit bread dusted with icing sugar is eaten at Christmas?", 1, "Lebkuchen", "Stollen", "Spekulatius", "Pfeffernüsse"),
            q("world-12", "AROUND_THE_WORLD", "What is the Catalan Christmas log that “brings” small presents called?", 0, "Caga Tió", "Olentzero", "El Gordo", "Tamborrada"));

    private static EmojiPuzzle e(String key, String emoji, String hint, String answer, String... alsoAccepted) {
        List<String> accepted = new java.util.ArrayList<>();
        accepted.add(answer);
        accepted.addAll(Arrays.asList(alsoAccepted));
        return new EmojiPuzzle(key, emoji, hint, answer, List.copyOf(accepted));
    }

    public static final List<EmojiPuzzle> EMOJI = List.of(
            e("emoji-01", "⛄🎩✨", "Song", "Frosty the Snowman", "Frosty"),
            e("emoji-02", "🔴👃🦌", "Song", "Rudolph the Red-Nosed Reindeer", "Rudolph"),
            e("emoji-03", "🏠👦😱", "Film", "Home Alone"),
            e("emoji-04", "🔔🔔🔔", "Song", "Jingle Bells"),
            e("emoji-05", "⚪🎄", "Song and film", "White Christmas"),
            e("emoji-06", "🧝🗽", "Film", "Elf"),
            e("emoji-07", "🚂❄️🎅", "Film", "The Polar Express"),
            e("emoji-08", "💚😠🎁", "Film", "The Grinch", "How the Grinch Stole Christmas", "Grinch"),
            e("emoji-09", "🤫🌙", "Carol", "Silent Night"),
            e("emoji-10", "🥛🍪🎅", "Tradition", "Milk and cookies", "Cookies and milk", "Milk and cookies for Santa"),
            e("emoji-11", "💋🌿", "Tradition", "Mistletoe", "Kissing under the mistletoe"),
            e("emoji-12", "🎅🔜🏙️", "Song", "Santa Claus Is Coming to Town", "Santa is coming to town"),
            e("emoji-13", "🍪👨", "Treat", "Gingerbread man", "Gingerbread"),
            e("emoji-14", "🎄🧦", "Decoration", "Christmas stocking", "Stocking", "Stockings"),
            e("emoji-15", "👻👻👻📖", "Book", "A Christmas Carol", "Christmas Carol"),
            e("emoji-16", "🥜🔨💃", "Ballet", "The Nutcracker", "Nutcracker"),
            e("emoji-17", "🙌🎄", "Carol", "O Christmas Tree", "Oh Christmas Tree", "O Tannenbaum"),
            e("emoji-18", "🔥🌰", "Song lyric", "Chestnuts roasting on an open fire", "Chestnuts roasting", "Roasting chestnuts", "The Christmas Song"));

    public static final List<Challenge> CHALLENGES = List.of(
            new Challenge("daily-01", "Spread a greeting", "Send a festive greeting to someone in your event."),
            new Challenge("daily-02", "Song of the day", "Share your favourite Christmas song and why you love it."),
            new Challenge("daily-03", "Dress the part", "Wear something festive today: a jumper, a hat or a bright pair of socks."),
            new Challenge("daily-04", "Small kindness", "Do one small, kind thing for someone without being asked."),
            new Challenge("daily-05", "Perfect morning", "Describe your perfect Christmas morning in one sentence."),
            new Challenge("daily-06", "Cracker joke", "Tell your best (or worst) Christmas joke."),
            new Challenge("daily-07", "Family tradition", "Describe a holiday tradition from your family or culture."),
            new Challenge("daily-08", "Cosy break", "Take ten minutes for a warm drink and a proper break."),
            new Challenge("daily-09", "Thank you", "Write a short thank-you note to someone who helped you this year."),
            new Challenge("daily-10", "New language", "Learn how to say “Merry Christmas” in a language you don’t speak."),
            new Challenge("daily-11", "Winter walk", "Go for a ten-minute walk and notice something beautiful."),
            new Challenge("daily-12", "Film night", "Recommend a Christmas film everyone should watch."),
            new Challenge("daily-13", "Deck the desk", "Decorate your desk or a corner of your home."),
            new Challenge("daily-14", "Festive recipe", "Share a festive recipe or treat you love."),
            new Challenge("daily-15", "Give it away", "Find one thing you no longer need and donate it."),
            new Challenge("daily-16", "Hum along", "Hum or sing a carol while you work (quietly counts)."),
            new Challenge("daily-17", "Paper snowflake", "Make a paper snowflake and put it somewhere visible."),
            new Challenge("daily-18", "Best gift ever", "Share the most memorable gift you have ever received."),
            new Challenge("daily-19", "Three good things", "Write down three things you are grateful for this year."),
            new Challenge("daily-20", "Sincere compliment", "Give someone a sincere compliment today."),
            new Challenge("daily-21", "Try a treat", "Try a festive food or drink you have never had before."),
            new Challenge("daily-22", "Reconnect", "Message someone you haven’t spoken to in a while."),
            new Challenge("daily-23", "Looking ahead", "Share one hope or resolution for the new year."),
            new Challenge("daily-24", "Light it up", "Find the most festive lights or decoration near you and describe them."));

    public static final List<SpinOutcome> SPIN_OUTCOMES = List.of(
            new SpinOutcome("spin-joke", "Share a joke", "Post your best Christmas joke on the Christmas Wall."),
            new SpinOutcome("spin-card", "Send a card", "Send a greeting card to someone in this event."),
            new SpinOutcome("spin-challenge", "Daily challenge", "Complete today’s daily challenge."),
            new SpinOutcome("spin-carol", "Carol time", "Hum or sing a verse of your favourite carol."),
            new SpinOutcome("spin-compliment", "Compliment", "Give someone a sincere compliment today."),
            new SpinOutcome("spin-photo", "Festive photo", "Share a festive photo on the Christmas Wall."),
            new SpinOutcome("spin-memory", "Memory lane", "Tell someone your favourite Christmas memory."),
            new SpinOutcome("spin-stretch", "Snow angel stretch", "Take a two-minute stretch break."),
            new SpinOutcome("spin-future", "Note to self", "Write a kind note to your future self."),
            new SpinOutcome("spin-film", "Film pick", "Recommend a Christmas film to the group."),
            new SpinOutcome("spin-wishes", "Three wishes", "Wish three people happy holidays today."),
            new SpinOutcome("spin-word", "Festive word", "Learn a festive word in another language."));

    public static final List<CardTemplate> CARD_TEMPLATES = List.of(
            new CardTemplate("SNOWY_NIGHT", "Snowy night"),
            new CardTemplate("GINGERBREAD", "Gingerbread"),
            new CardTemplate("CANDY_CANE", "Candy cane"),
            new CardTemplate("GOLDEN_STAR", "Golden star"),
            new CardTemplate("REINDEER", "Reindeer"),
            new CardTemplate("MISTLETOE", "Mistletoe"),
            new CardTemplate("FIREPLACE", "Cosy fireplace"),
            new CardTemplate("WINTER_FOREST", "Winter forest"));

    private static final Map<String, TriviaQuestion> TRIVIA_BY_KEY = index(TRIVIA, TriviaQuestion::key);
    private static final Map<String, EmojiPuzzle> EMOJI_BY_KEY = index(EMOJI, EmojiPuzzle::key);
    private static final Map<String, SpinOutcome> SPIN_BY_KEY = index(SPIN_OUTCOMES, SpinOutcome::key);
    private static final Map<String, Challenge> CHALLENGE_BY_KEY = index(CHALLENGES, Challenge::key);

    private static <T> Map<String, T> index(List<T> items, Function<T, String> key) {
        return items.stream().collect(Collectors.toMap(key, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    public static Optional<TriviaQuestion> trivia(String key) {
        return Optional.ofNullable(TRIVIA_BY_KEY.get(key));
    }

    public static Optional<EmojiPuzzle> emoji(String key) {
        return Optional.ofNullable(EMOJI_BY_KEY.get(key));
    }

    public static Optional<SpinOutcome> spin(String key) {
        return Optional.ofNullable(SPIN_BY_KEY.get(key));
    }

    public static Optional<Challenge> challenge(String key) {
        return Optional.ofNullable(CHALLENGE_BY_KEY.get(key));
    }

    public static boolean isTriviaSet(String key) {
        return TRIVIA_SETS.stream().anyMatch(s -> s.key().equals(key));
    }

    public static boolean isCardTemplate(String key) {
        return CARD_TEMPLATES.stream().anyMatch(t -> t.key().equals(key));
    }

    /** Today's challenge for an event: rotates daily, offset per event so events differ. */
    public static Challenge challengeFor(UUID eventId, LocalDate day) {
        int offset = Math.floorMod(eventId.hashCode(), CHALLENGES.size());
        return CHALLENGES.get(Math.floorMod(day.toEpochDay() + offset, CHALLENGES.size()));
    }

    // ------------------------------------------------------------------ answer checking

    /** Lower case, no accents or punctuation, single spaces, no leading article. */
    static String normalize(String value) {
        String s = Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
        s = s.replace("&", " and ").replaceAll("[^a-z0-9]+", " ").trim().replaceAll("\\s+", " ");
        return s.replaceFirst("^(the|a|an) ", "");
    }

    /** Accepts small typos: one edit for answers of 5+ characters, two for 12+. */
    public static boolean matches(EmojiPuzzle puzzle, String guess) {
        String g = normalize(guess);
        if (g.isEmpty()) {
            return false;
        }
        for (String answer : puzzle.accepted()) {
            String a = normalize(answer);
            int allowed = a.length() >= 12 ? 2 : a.length() >= 5 ? 1 : 0;
            if (a.equals(g) || distance(a, g, allowed) <= allowed) {
                return true;
            }
        }
        return false;
    }

    /** Levenshtein distance, giving up early once it exceeds {@code limit}. */
    static int distance(String a, String b, int limit) {
        if (Math.abs(a.length() - b.length()) > limit) {
            return limit + 1;
        }
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                rowMin = Math.min(rowMin, cur[j]);
            }
            if (rowMin > limit) {
                return limit + 1;
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[b.length()];
    }
}

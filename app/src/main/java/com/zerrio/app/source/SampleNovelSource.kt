package com.zerrio.app.source

import com.zerrio.app.data.model.NovelStatus

/**
 * Built-in offline catalog with original sample light novel stories so the app
 * is immediately browsable, downloadable, and readable out of the box.
 */
class SampleNovelSource : NovelSource {
    override val id: String = ID
    override val name: String = "Zerrio Showcase"
    override val lang: String = "en"
    override val baseUrl: String = "https://zerrio.local"

    private data class SeedNovel(
        val remote: RemoteNovel,
        val chapters: List<Pair<RemoteChapter, String>>
    )

    private val catalog: List<SeedNovel> = listOf(
        SeedNovel(
            remote = RemoteNovel(
                sourceId = ID,
                url = "sample://clockwork-archivist",
                title = "The Clockwork Archivist",
                author = "E. Renfield",
                description = "Beneath the glass spires of Aethelgard lies an infinite library whose shelves rearrange themselves every midnight. When apprentice archivist Mio discovers a book that writes tomorrow's obituary in real time, she must rewrite a century of forgotten decrees before dawn.",
                genres = listOf("Fantasy", "Mystery", "Steampunk"),
                status = NovelStatus.ONGOING
            ),
            chapters = listOf(
                RemoteChapter("sample://clockwork-archivist/ch1", "Chapter 1: Midnight Bells", 1f) to
                    """
                    The brass bells of Aethelgard never struck twelve twice—except on the night Mio dropped the ledger of ash.

                    She had been shelving volume four thousand of the harbor treaties when the aisle groaned. The cedar stacks slid smoothly along their recessed iron tracks, folding two corridors into one and sealing the lantern nook behind a wall of bound parchment.

                    "Again?" Mio muttered, adjusting the brass spectacles strapped to her brow. "The curators promised the spring gears were calibrated this month."

                    Resting squarely on the new lectern was a slim folio wrapped in slate-blue linen. No catalog stamp marked its spine. When she pressed her palm to the cover, it felt faintly warm, like a pocket watch worn beneath a winter coat.

                    She opened to the first leaf. Ink moved across the grain before her eyes, drawing delicate serif letters that smelled faintly of ozone and rain:

                    *Entry 01 — The North Lock will fail at the third chime. The apprentice who stands beside the lantern will hear the ocean speak her name.*

                    Far below the library vaults, the city's floodgates groaned.
                    """.trimIndent(),
                RemoteChapter("sample://clockwork-archivist/ch2", "Chapter 2: The Glass Stair", 2f) to
                    """
                    Mio took the folio beneath her arm and hurried down the spiral stair that hugged the central pendulum.

                    Each step hummed beneath her boots as the counterweight descended past the seventh gallery. Through the stained panes overhead, the moon hung pale and split in two by drifting mist.

                    At the base of the stair stood Warden Halen, his wool coat dusted with silver oil. "You're off the night roster, Mio."

                    "The east aisle shifted into the flood-index," she said, holding out the slate-blue book. "And this started writing on its own."

                    Halen did not touch it. Instead, his eyes narrowed at the ink along the margin. "Put that away before the bell-master sees the crest. That binding belongs to the closed wing—the wing that burned before you were born."

                    A sharp metallic snap echoed from the harbor duct. Cold mist poured through the floor grates, carrying the unmistakable salt tang of the deep channel.
                    """.trimIndent(),
                RemoteChapter("sample://clockwork-archivist/ch3", "Chapter 3: Brass and Ink", 3f) to
                    """
                    Down in the cistern vault, the water shimmered with pale clock-light.

                    The North Lock had not collapsed; it had opened inward, turning the dry conduit into a quiet mirror. On the surface drifted dozens of folded paper lanterns, each carrying a single inked numeral.

                    Mio crouched by the stone rim. Inside her coat pocket, the folio warmed again. She flipped it open and found a fresh line waiting:

                    *Entry 02 — To close the gate, return what the first archivist borrowed.*

                    Halen exhaled slowly beside her. "My grandfather always said the city wasn't built to keep the tide out. It was built to keep a promise in."

                    From the far end of the canal came the slow, rhythmic ticking of a machine that had been waiting in the dark for a hundred years.
                    """.trimIndent()
            )
        ),
        SeedNovel(
            remote = RemoteNovel(
                sourceId = ID,
                url = "sample://orbit-of-paper-stars",
                title = "Orbit of Paper Stars",
                author = "H. Takahashi",
                description = "Aboard a retired relay station drifting past Jupiter's outer ring, two radio operators intercept folded origami blueprints beamed from an uncharted beacon. Each signal brings them closer to a lost expedition—and a sky that shouldn't exist.",
                genres = listOf("Sci-Fi", "Slice of Life", "Mystery"),
                status = NovelStatus.ONGOING
            ),
            chapters = listOf(
                RemoteChapter("sample://orbit-of-paper-stars/ch1", "Chapter 1: Static at 1420 MHz", 1f) to
                    """
                    The kettle aboard Relay Nine whistled softly in microgravity, venting a thin ribbon of steam toward the cabin air scrubber.

                    Sora tapped the ceramic mug free of its magnetic pad and drifted toward the narrow observation slit. Beyond the scratched viewport, Jupiter's cloud bands rolled past in silent ribbons of amber and cream.

                    Then the old analog receiver clicked on by itself.

                    It wasn't telemetry, and it wasn't the weekly cargo beacon from Europa. It was a slow, deliberate sequence of pulses—three long, two short, a pause, and then the unmistakable crackle of a human voice humming a lullaby.

                    "Nadia," Sora called over her shoulder. "Are you looping the archive tapes again?"

                    From the hydroponics bay came the rustle of basil leaves. "My hands are full of soil pellets. That signal is coming from the dark side of the ring."
                    """.trimIndent(),
                RemoteChapter("sample://orbit-of-paper-stars/ch2", "Chapter 2: Folded Coordinates", 2f) to
                    """
                    When they plotted the pulses on the thermal printer, the waveform didn't resemble a star map. It looked like a crease pattern.

                    Nadia snipped the paper strip clean and laid it flat against the drafting table, pinning the corners with tiny hex nuts. "Valley fold, mountain fold, reverse tuck... Sora, this is a crane."

                    "Who broadcasts origami instructions from deep orbit?"

                    "Someone who expects a computer to filter out noise—and a person to stay curious."

                    Fold by fold, the printed coordinates lined up inside the crease marks. When the final wing snapped into place, three small holes along the spine framed a single drifting point just outside the station's charted horizon.
                    """.trimIndent()
            )
        ),
        SeedNovel(
            remote = RemoteNovel(
                sourceId = ID,
                url = "sample://lanterns-of-kurogane",
                title = "Lanterns of Kurogane",
                author = "K. Morita",
                description = "Every autumn, spirits cross the iron bridge of Kurogane to trade forgotten memories for warm bowls of broth. Rin inherits her grandmother's tiny stall—along with a debt owed to a polite fox wearing a rail conductor's cap.",
                genres = listOf("Supernatural", "Fantasy", "Cozy"),
                status = NovelStatus.COMPLETED
            ),
            chapters = listOf(
                RemoteChapter("sample://lanterns-of-kurogane/ch1", "Chapter 1: First Steam", 1f) to
                    """
                    The iron bridge hummed when the first autumn train crossed at dusk, rattling the wooden sign above the ramen stall.

                    Rin wiped down the cedar counter and checked the ladle. Three cedar stools, one chipped teapot, and a tin box filled with brass tokens her grandmother had called "bridge fare."

                    The red noren curtain parted cleanly. A tall gentleman in a pressed navy coat stepped inside, tipping a rail conductor's cap slightly tilted over two bright amber ears.

                    "Good evening," the fox said warmly. "The miso smells just as it did forty winters ago. Might I have a bowl—and perhaps a moment to discuss an old ledger?"

                    Rin blinked, then set a steaming bowl gently before him. "You can eat first. Ledgers taste terrible cold."
                    """.trimIndent(),
                RemoteChapter("sample://lanterns-of-kurogane/ch2", "Chapter 2: The Brass Ticket", 2f) to
                    """
                    After the last drop of broth disappeared, the fox produced a punched brass ticket stamped with the station name *Cloudbreak*—a stop that had disappeared from the municipal map in 1954.

                    "Your grandmother lent me her umbrella during the typhoon," he explained, sliding the ticket beside the chopsticks. "And she refused interest. So I keep the lantern lit whenever the bridge remembers the old track."

                    Outside, paper lamps blinked awake one by one across the iron arches, stretching far above the river mist until they vanished into the clouds.
                    """.trimIndent()
            )
        )
    )

    override suspend fun fetchPopular(page: Int): List<RemoteNovel> {
        return if (page <= 1) catalog.map { it.remote } else emptyList()
    }

    override suspend fun fetchSearch(query: String, page: Int): List<RemoteNovel> {
        if (page > 1) return emptyList()
        val q = query.trim().lowercase()
        if (q.isBlank()) return fetchPopular(1)
        return catalog.map { it.remote }.filter {
            it.title.lowercase().contains(q) ||
                it.author.lowercase().contains(q) ||
                it.genres.any { g -> g.lowercase().contains(q) }
        }
    }

    override suspend fun fetchNovelDetails(novel: RemoteNovel): RemoteNovel {
        return catalog.firstOrNull { it.remote.url == novel.url }?.remote ?: novel
    }

    override suspend fun fetchChapters(novelUrl: String): List<RemoteChapter> {
        return catalog.firstOrNull { it.remote.url == novelUrl }?.chapters?.map { it.first } ?: emptyList()
    }

    override suspend fun fetchChapterContent(chapterUrl: String): String {
        for (seed in catalog) {
            seed.chapters.firstOrNull { it.first.url == chapterUrl }?.let { return it.second }
        }
        return "Chapter content could not be loaded."
    }

    companion object {
        const val ID = "zerrio_showcase"
    }
}

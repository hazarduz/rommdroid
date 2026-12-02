package com.rommdroid

import com.rommdroid.ra.RaClient
import com.rommdroid.ra.RaException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Parses the sample responses from https://api-docs.retroachievements.org. */
class RaClientTest {
    private val server = MockWebServer()
    private lateinit var client: RaClient
    private val login = RaClient.Login("MaxMilyin", "KEY123")

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                if (url.queryParameter("y") != "KEY123") return MockResponse().setResponseCode(401)
                return when (url.encodedPath.substringAfterLast('/')) {
                    "API_GetUserProfile.php" -> json("""{"User":"MaxMilyin","UserPic":"/UserPic/MaxMilyin.png","MemberSince":"2016-01-02 00:43:04","RichPresenceMsg":"Playing Sonic","LastGameID":19504,"TotalPoints":399597,"TotalSoftcorePoints":12,"TotalTruePoints":1599212,"ID":16446}""")
                    "API_GetUserCompletionProgress.php" -> json("""{"Count":2,"Total":2,"Results":[
                        {"GameID":1,"Title":"Sonic the Hedgehog","ConsoleID":1,"MaxPossible":23,"NumAwarded":23,"NumAwardedHardcore":23,"HighestAwardKind":"mastered"},
                        {"GameID":14402,"Title":"Dragster","ConsoleID":25,"MaxPossible":12,"NumAwarded":4,"NumAwardedHardcore":0,"HighestAwardKind":null}]}""")
                    "API_GetGameInfoAndUserProgress.php" -> json("""{"ID":1,"Title":"Sonic the Hedgehog","ConsoleID":1,"ImageIcon":"/Images/067895.png","ConsoleName":"Mega Drive","NumDistinctPlayers":27080,"NumAchievements":2,
                        "Achievements":{
                          "9":{"ID":9,"NumAwarded":24273,"Title":"That Was Easy","Description":"Complete the first act in Green Hill Zone","Points":3,"BadgeName":"250336","DisplayOrder":1,"type":"progression","DateEarnedHardcore":"2016-03-12 17:47:29","DateEarned":"2016-03-12 17:47:29"},
                          "10":{"ID":10,"NumAwarded":100,"Title":"Speed Run","Description":"Beat it fast","Points":25,"BadgeName":"250337","DisplayOrder":2}},
                        "NumAwardedToUser":1,"HighestAwardKind":null}""")
                    "API_GetGameList.php" -> json("""[{"Title":"Advanced Busterhawk","ID":3684,"ConsoleID":1,"Hashes":["8BD4A97783CDA077C342173DF0A9B51E","a13ab653a20fb383337fab1e52ddb0df"]}]""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        client = RaClient(OkHttpClient(), server.url("/API/").toString())
    }

    @After fun stop() = server.shutdown()

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    @Test fun profile() = runBlocking {
        val p = client.profile(login)
        assertEquals("MaxMilyin", p.user)
        assertEquals(399597, p.points)
        assertEquals("https://media.retroachievements.org/UserPic/MaxMilyin.png", p.avatarUrl)
        val req = server.takeRequest()
        assertEquals("MaxMilyin", req.requestUrl!!.queryParameter("u"))
        assertTrue(req.getHeader("User-Agent")!!.startsWith("RomMDroid/"))
    }

    @Test fun completion() = runBlocking {
        val list = client.completion(login)
        assertEquals(2, list.size)
        assertTrue(list[0].isMastered)
        assertEquals(4, list[1].best)
        assertEquals(false, list[1].isMastered)
    }

    @Test fun gameWithUnlocks() = runBlocking {
        val g = client.game(login, 1)
        assertEquals(2, g.total)
        assertEquals(1, g.earned)
        assertEquals(1, g.earnedHardcore)
        assertEquals(3, g.earnedPoints)
        val easy = g.achievements.first { it.id == 9 }
        assertEquals("https://media.retroachievements.org/Badge/250336.png", easy.badgeUrl)
        assertEquals("https://media.retroachievements.org/Badge/250336_lock.png", easy.lockedBadgeUrl)
        assertNull(g.achievements.first { it.id == 10 }.earnedAt)
    }

    @Test fun hashListIsLowerCased() = runBlocking {
        val m = client.hashes(login, 1)
        assertEquals(3684, m["8bd4a97783cda077c342173df0a9b51e"])
        assertEquals(3684, m["a13ab653a20fb383337fab1e52ddb0df"])
    }

    @Test(expected = RaException::class) fun wrongKeyIsRejected() = runBlocking<Unit> {
        client.profile(RaClient.Login("MaxMilyin", "WRONG"))
    }
}

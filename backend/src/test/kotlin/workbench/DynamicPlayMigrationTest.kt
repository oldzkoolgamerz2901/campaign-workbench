package workbench

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import java.util.UUID

class DynamicPlayMigrationTest : StringSpec({
    "V38 returns both populated piles in order and preserves other session data" {
        PostgreSQLContainer("postgres:${System.getProperty("workbench.postgres.version")}").use { db ->
            db.start()
            fun migrate(version: String) = Flyway.configure().dataSource(db.jdbcUrl, db.username, db.password)
                .defaultSchema("workbench_setup").target(version).load().migrate()
            migrate("37")
            val session = UUID.randomUUID()
            val campaign = UUID.randomUUID()
            val ids = List(7) { UUID.randomUUID() }
            val state = """{"session":"$session","revision":4,"sessionCards":["${ids[0]}"],"used":["${ids[1]}"],"activeSceneItemId":"${ids[2]}","pile1":{"name":"One","items":["${ids[3]}","${ids[4]}"],"cover":"${ids[4]}"},"pile2":{"name":"Two","items":["${ids[5]}"],"cover":"${ids[5]}"}}"""
            DriverManager.getConnection(db.jdbcUrl, db.username, db.password).use { connection ->
                connection.createStatement().use { sql ->
                    sql.executeUpdate("INSERT INTO campaigns.campaign(id,name,directory,include_patterns,exclude_patterns,revision) VALUES ('$campaign','Play','play','[]','[]',0)")
                    sql.executeUpdate("INSERT INTO preparation.session(id,campaign,revision,title,objective,notes) VALUES ('$session','$campaign',1,'Test','','Prep notes')")
                    sql.executeUpdate("INSERT INTO playthroughs.tabletop_workspace VALUES ('$session',4,'$state')")
                    sql.executeUpdate("INSERT INTO playthroughs.play_note(id,session,state) VALUES ('${ids[6]}','$session','{}')")
                    migrate("38")
                    sql.executeQuery("""SELECT revision, state::jsonb = '{"session":"$session","revision":5,"sessionCards":["${ids[3]}","${ids[4]}","${ids[5]}","${ids[0]}"],"used":["${ids[1]}"],"activeSceneItemId":"${ids[2]}","piles":[]}'::jsonb FROM playthroughs.tabletop_workspace""").use {
                        it.next() shouldBe true
                        it.getLong(1) shouldBe 5L
                        it.getBoolean(2) shouldBe true
                    }
                    sql.executeQuery("SELECT n.state,s.notes FROM playthroughs.play_note n JOIN preparation.session s ON n.session=s.id").use {
                        it.next() shouldBe true
                        it.getString(1) shouldBe "{}"
                        it.getString(2) shouldBe "Prep notes"
                    }
                }
            }
        }
    }
})

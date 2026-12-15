package io.github.luannamorim.myfinance.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.luannamorim.myfinance.core.time.FakeTimeSource
import io.github.luannamorim.myfinance.domain.cash.RecurrenceRule
import io.github.luannamorim.myfinance.domain.model.EntryKind
import io.github.luannamorim.myfinance.domain.model.OccurrenceState
import io.github.luannamorim.myfinance.testutil.asset
import io.github.luannamorim.myfinance.testutil.brl
import io.github.luannamorim.myfinance.testutil.d
import io.github.luannamorim.myfinance.testutil.inMemoryDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class OwnerRepositoryTest {

    private val db = inMemoryDb(seed = true)
    private val time = FakeTimeSource()
    private var changes = 0
    private val owners = OwnerRepository(db, time, BackupTrigger { changes++ })
    private val cash = CashRepository(db, time, BackupTrigger { })
    private var software = 0L

    @Before
    fun setUp() = runBlocking {
        software = db.categoryDao().getAll().first { it.seedKey == "expense.subscriptions" }.id
        time.set("2026-12-15")
    }

    @After
    fun close() = db.close()

    private fun expense(name: String, ownerId: Long?, rule: RecurrenceRule? = null, date: String = "2026-12-03") =
        TransactionDraft(name, software, EntryKind.EXPENSE, brl("84.00"), d(date), rule, ownerId = ownerId)

    @Test
    fun create_appendsInOrder_trimsTheName_andRenames() = runBlocking<Unit> {
        val company = owners.create("  My Company ")
        val app = owners.create("App project")
        assertEquals(listOf("My Company", "App project"), owners.observeAll().first().map { it.name })
        assertEquals(listOf(company, app), owners.observeAll().first().map { it.id })

        owners.rename(company, "Company Ltd")
        assertEquals("Company Ltd", owners.observeAll().first().first { it.id == company }.name)
        assertEquals(3, changes)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { owners.create(" ") } }
    }

    @Test
    fun delete_unused_removes_butInUse_onlyArchives() = runBlocking<Unit> {
        val unused = owners.create("Old idea")
        assertEquals(DeleteResult.DELETED, owners.delete(unused))

        val company = owners.create("My Company")
        cash.create(expense("Workspace", company))
        assertEquals(DeleteResult.IN_USE, owners.delete(company))
        owners.setArchived(company, true)
        val stored = owners.observeAll().first().single()
        assertTrue(stored.archived)
        assertEquals(mapOf(company to 1), owners.observeCounts().first())
    }

    @Test
    fun recurring_copiesTheOwnerToEveryOccurrence_andAnEditMovesPendingOnes() = runBlocking<Unit> {
        val company = owners.create("My Company")
        val id = cash.create(expense("Workspace", company, RecurrenceRule.MONTHLY))
        val generated = cash.snapshot().occurrences.filter { it.templateId == id }
        assertEquals(13, generated.size)
        assertTrue(generated.all { it.ownerId == company })

        // Pay December, then move the recurring expense back to personal: December keeps its owner.
        val december = generated.minBy { it.dueDate }
        cash.confirm(december.id, brl("84.00"), d("2026-12-03"), null)
        cash.updateTemplate(id, expense("Workspace", null, RecurrenceRule.MONTHLY), nextDueDate = null)

        val after = cash.snapshot().occurrences.filter { it.templateId == id }
        assertEquals(company, after.single { it.id == december.id }.ownerId)
        assertTrue(after.filter { it.state == OccurrenceState.PENDING }.all { it.ownerId == null })
        assertNull(cash.template(id)!!.ownerId)
    }

    @Test
    fun oneTime_keepsItsOwner_andTransfersRefuseOne() = runBlocking<Unit> {
        val company = owners.create("My Company")
        val id = cash.create(expense("Accountant", company, date = "2026-12-10"))
        assertEquals(company, cash.occurrence(id)!!.ownerId)
        cash.updateStandalone(id, expense("Accountant", null, date = "2026-12-10"))
        assertNull(cash.occurrence(id)!!.ownerId)

        val category = db.categoryDao().getAllAssetCategories().first().id
        val assetId = db.portfolioDao().insertAsset(asset(category))
        val transfer = TransactionDraft("", null, EntryKind.TRANSFER_OUT, brl("100.00"), d("2026-12-20"), null, assetId = assetId, ownerId = company)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { cash.create(transfer) } }
    }

    @Test
    fun anUnknownOwner_isRefused() {
        assertThrows(IllegalStateException::class.java) { runBlocking { cash.create(expense("Workspace", 999)) } }
    }
}

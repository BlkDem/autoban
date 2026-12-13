package com.blkdem.autoban.telegram

import com.blkdem.autoban.data.CallEvent
import com.blkdem.autoban.rules.Action
import com.blkdem.autoban.rules.CallInfo
import com.blkdem.autoban.rules.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BotCommandsTest {
    @Test fun parse() {
        assertEquals(BotCommand.Help, BotCommand.parse("/start"))
        assertEquals(BotCommand.Stats, BotCommand.parse("/stats@maxautobanbot"))
        assertEquals(BotCommand.Last(10), BotCommand.parse("/last"))
        assertEquals(BotCommand.Last(5), BotCommand.parse("/last 5"))
        assertEquals(BotCommand.Last(50), BotCommand.parse("/last 999"))
        assertEquals(BotCommand.Ban("+79123456789"), BotCommand.parse("/ban 8 (912) 345-67-89"))
        assertEquals(BotCommand.Ban("+7495*"), BotCommand.parse("/ban +7495*"))
        assertEquals(BotCommand.Ban("+7495*"), BotCommand.parse("/ban +7 (495) *"))
        assertEquals(BotCommand.Unban("+79123456789"), BotCommand.parse("/UNBAN +79123456789"))
        assertEquals(BotCommand.White("+79123456789"), BotCommand.parse("/white 9123456789"))
        assertTrue(BotCommand.parse("/ban") is BotCommand.Unknown)
        assertTrue(BotCommand.parse("/ban re:(") is BotCommand.Unknown)
        assertEquals(BotCommand.Who("+79123456789"), BotCommand.parse("/who 8 912 345-67-89"))
        assertTrue(BotCommand.parse("/who") is BotCommand.Unknown)
        assertTrue(BotCommand.parse("/foo") is BotCommand.Unknown)
        assertNull(BotCommand.parse("привет"))
        assertEquals(BotCommand.BanMask("*уралсиб*"), BotCommand.parse("/banmark уралсиб"))
        assertEquals(BotCommand.BanMask("*:*реклам*"), BotCommand.parse("/banmark *:*реклам*"))
        assertEquals(BotCommand.BanMask("*пао банк уралсиб*"), BotCommand.parse("/banmark пао банк уралсиб"))
        assertTrue(BotCommand.parse("/banmark") is BotCommand.Unknown)
    }

    @Test fun banByLabelButtons() {
        assertEquals(BotCommand.BanLabel(321), BotCommand.fromCallback("bmark:321"))
        assertEquals(BotCommand.DropRule(7), BotCommand.fromCallback("unrule:7"))
        assertNull(BotCommand.fromCallback("bmark:x"))

        fun ev(name: String?, source: Decision.Source = Decision.Source.DEFAULT, action: Action = Action.ALLOW) = CallEvent(
            id = 321, timestamp = 0, rawNumber = "+79649523709", number = "+79649523709",
            presentation = CallInfo.Presentation.PRESENTED, callerName = name, simSlot = 1, simLabel = null,
            action = action, source = source, ruleId = null, ruleName = null, dryRun = null, wouldAction = action,
        )
        val b = BotPoller.buttonsFor(ev("ПАО БАНК УРАЛСИБ"))
        assertEquals(TelegramClient.Button("🏷 Бан по маркировке", "bmark:321", newRow = true), b.last())
        assertEquals(TelegramClient.Button("🏷 Бан по маркировке", "bmark:321", newRow = true), BotPoller.liveButtons(ev("Ростелеком: связь")).last())
        // Без подписи, с номером вместо имени, «без маркировки» или уже сброшен правилом — кнопки нет.
        for (e in listOf(ev(null), ev("0765704732"), ev("Звонок без маркировки"), ev("ПАО БАНК УРАЛСИБ", Decision.Source.RULE, Action.BAN))) {
            assertTrue(e.callerName.toString(), BotPoller.buttonsFor(e).none { it.data.startsWith("bmark:") })
        }
        // Вторым рядом.
        val kb = TelegramClient.keyboard(b).toString()
        assertTrue(kb, kb.contains("""}],[{"text":"🏷 Бан по маркировке","callback_data":"bmark:321"}]]"""))
    }

    @Test fun messageBodyWithButtons() {
        val body = TelegramClient.messageBody(
            "42", "hi", silent = true,
            buttons = listOf(TelegramClient.Button("🔓 Разбанить", "unban:+79123456789"), TelegramClient.Button("✅", "white:+79123456789")),
        ).toString()
        assertEquals(
            """{"chat_id":"42","text":"hi","parse_mode":"HTML","disable_web_page_preview":true,"disable_notification":true,""" +
                """"reply_markup":{"inline_keyboard":[[{"text":"🔓 Разбанить","callback_data":"unban:+79123456789"},{"text":"✅","callback_data":"white:+79123456789"}]]}}""",
            body,
        )
        assertTrue("unban:+79123456789".toByteArray().size <= 64)
        assertTrue(!TelegramClient.messageBody("1", "x", false, emptyList()).toString().contains("reply_markup"))
    }

    @Test fun callbacks() {
        assertEquals(BotCommand.Ban("+79123456789"), BotCommand.fromCallback("ban:+79123456789"))
        assertEquals(BotCommand.Unban("+79123456789"), BotCommand.fromCallback("unban:89123456789"))
        assertEquals(BotCommand.White("+79123456789"), BotCommand.fromCallback("white:+79123456789"))
        assertEquals(BotCommand.Hang("+79123456789"), BotCommand.fromCallback("hang:+79123456789"))
        assertEquals(BotCommand.Hang(null), BotCommand.fromCallback("hang:-"))
        assertNull(BotCommand.fromCallback("drop:+79123456789"))
        assertNull(BotCommand.fromCallback("ban:"))
        assertNull(BotCommand.fromCallback("garbage"))
    }
}

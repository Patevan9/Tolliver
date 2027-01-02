package com.example.scoutface

import android.app.AlertDialog
import android.content.Context

/**
 * The privacy policy, in one place: Settings and the welcome screens both show it, and
 * privacy.html (for the website and the Google Play listing) must say the same things.
 * Change all of them together whenever what is stored or sent changes.
 */
object LegalText {

    const val PRIVACY_POLICY =
        "Tolliver · Lippy Tech Labs (Patrick Evan Lippy)\nEffective date: December 29, 2026\n\n" +

        "THE SHORT VERSION\n" +
        "Tolliver lives on your phone. We have no servers. We never receive your conversations, memories, pictures or " +
        "face data, unless you choose to send us something. There are no accounts, ads or " +
        "tracking. Some features you choose to use do contact other companies, listed below.\n\n" +

        "WHAT STAYS ON YOUR PHONE\n" +
        "Facts you teach him, names, past chats, his journal, habits he notices (such as " +
        "topics you often talk about), and technical logs. They are kept until you ask him " +
        "to forget something, use Reset Memory, clear the app's data or uninstall. Technical " +
        "logs are removed after 7 days. Memory files are not included in Google cloud " +
        "backup. When you move to a new phone, Android may copy facts, habits and chats to " +
        "it, but never face data or API keys.\n\n" +

        "FACES\n" +
        "Tolliver uses the camera to notice and look at people while the app is open. " +
        "Pictures are not saved. When you introduce someone, he turns their face into a set " +
        "of numbers (face recognition data) so he can know them next time. It is stored only " +
        "on your phone, used only for that, and never sold or shared by us. It leaves your phone only if you save " +
        "his memories to a file and choose to include faces. That file is locked with your password. To check whether " +
        "he knows someone, he briefly makes the same numbers for a face he sees, but he does " +
        "not save them for people you have not introduced. Please ask people before you introduce them. Say " +
        "\"forget\" and their name to erase one person's face, or use Reset Memory to erase " +
        "everyone's.\n\n" +

        "YOUR VOICE\n" +
        "Tolliver listens while the app is open and does not save recordings. Your phone's " +
        "own speech service, usually Google's, turns speech into text. Tolliver asks it to " +
        "work offline, but it may use the internet if your phone has no offline speech for " +
        "your language. That service follows its own privacy policy.\n\n" +

        "ONLINE FEATURES (OFF UNTIL YOU AGREE)\n" +
        "Cloud AI: with your own Google Gemini key, your question and up to 6 recent chat " +
        "messages are sent to Google, along with Tolliver's name and personality " +
        "instructions. Recent messages can contain names or personal details you or " +
        "Tolliver just said. His saved memories, habits, camera pictures and face data are " +
        "not sent. With a free Gemini key, Google may use what is sent to improve its " +
        "products, and people may review it. You must be 18 or older to use a Gemini key. " +
        "Google's own terms apply, and any charges are " +
        "between you and Google.\n" +
        "Weather: your approximate location is sent to the U.S. National Weather Service.\n\n" +

        "OTHER CONNECTIONS\n" +
        "The first setup downloads his offline brain from GitHub, which can see your " +
        "internet address as any website can. If you turn on Calendar Awareness, he reads " +
        "event titles and times on your phone and cannot change them. Google's on-device " +
        "vision tools may send Google technical usage information, but not your pictures.\n\n" +

        "WHEN YOU SHARE SOMETHING\n" +
        "A saved memory file is locked with your password and goes only where you choose to keep " +
        "it. If you pick an online place, that company stores the locked file. Diagnostic reports are sent only " +
        "when you choose to send them, to the person or app you pick. If you report a reply, you first see and " +
        "can edit what will be sent: the reason, the reply, your note and the app " +
        "version. It goes to us through Google Forms, only when you tap Send, without " +
        "your name or email address. Google handles it under its own privacy policy, and " +
        "we use it only to fix and improve Tolliver. Reports are not linked to you, so to " +
        "have one deleted, email us and tell us what it said. If you email us, we use your message " +
        "only to help you and fix problems. Ask us to delete it at any time.\n\n" +

        "CHILDREN\n" +
        "Tolliver is not directed at children under 13. A parent or guardian should decide " +
        "whether he may recognize a child in the home.\n\n" +

        "CHANGES AND CONTACT\n" +
        "If this policy changes, the date above will change and the new version will be in " +
        "the app. Questions or requests: lippytechlabs@gmail.com\n\n" +

        "Copyright © 2026 Patrick Evan Lippy. All rights reserved."

    fun showPrivacyPolicy(context: Context) {
        AlertDialog.Builder(context)
            .setTitle("Privacy Policy")
            .setMessage(PRIVACY_POLICY)
            .setPositiveButton("Close", null)
            .show()
    }
}

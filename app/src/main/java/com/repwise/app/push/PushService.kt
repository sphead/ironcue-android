package com.repwise.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.repwise.app.RepWiseApp

/** Receives Ironcue's push messages and keeps the server's copy of this phone's token current. */
class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        Push.register(applicationContext, (application as RepWiseApp).accounts)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        Push.show(applicationContext, message.data)
        // A request or an answer: refresh what the app shows about friends.
        runCatching { (application as RepWiseApp).friends.refresh() }
    }
}

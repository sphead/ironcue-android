package com.repwise.app

import android.app.Application
import com.repwise.app.auth.AccountStore
import com.repwise.app.data.RepWiseDatabase
import com.repwise.app.data.RepWiseRepository
import com.repwise.app.legal.LegalStore
import com.repwise.app.ml.StartingWeightModel

class RepWiseApp : Application() {
    val repository: RepWiseRepository by lazy {
        RepWiseRepository(RepWiseDatabase.create(this).dao(), estimator = { startingModel.estimate(it) })
    }
    val accounts: AccountStore by lazy { AccountStore(this) }
    val legal: LegalStore by lazy { LegalStore(this) }
    val training: com.repwise.app.data.TrainingStore by lazy { com.repwise.app.data.TrainingStore(this) }
    val startingModel: StartingWeightModel by lazy { StartingWeightModel(this) }
    val billing: com.repwise.app.billing.ProBilling by lazy { com.repwise.app.billing.ProBilling(this, accounts) }
    val partner: com.repwise.app.partner.PartnerManager by lazy { com.repwise.app.partner.PartnerManager(this, accounts) }
    val friends: com.repwise.app.partner.FriendsManager by lazy { com.repwise.app.partner.FriendsManager(this, accounts, partner) }
    val backup: com.repwise.app.sync.BackupManager by lazy { com.repwise.app.sync.BackupManager(this, repository, training, accounts) }

    override fun onCreate() {
        super.onCreate()
        com.repwise.app.telemetry.Telemetry.init(this)
        com.repwise.app.health.HealthSync.init(this)
        com.repwise.app.sync.Tombstones.init(this)
        com.repwise.app.ui.Photos.token = { accounts.sessionToken }
        backup   // creates the backup manager so changes can schedule a backup
        com.repwise.app.notify.CommunityCheck.schedule(this)
        com.repwise.app.push.Push.init(this)
        com.repwise.app.push.Push.register(this, accounts)
    }
}

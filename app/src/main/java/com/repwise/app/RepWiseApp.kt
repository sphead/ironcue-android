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
    val billing: com.repwise.app.billing.ProBilling by lazy { com.repwise.app.billing.ProBilling(this) }

    override fun onCreate() {
        super.onCreate()
        com.repwise.app.health.HealthSync.init(this)
    }
}

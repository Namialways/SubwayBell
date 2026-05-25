package com.subwaybell.core.alerts

import com.subwaybell.core.domain.model.AlertMode

interface AlertPlayer {
    fun playTransferAlert(mode: AlertMode)

    fun playDestinationAlert(mode: AlertMode)

    fun stop()
}

package com.barberia.feature.booking.domain.testing

import com.barberia.feature.booking.domain.repository.StaffAlertStore
import java.time.Instant

class FakeStaffAlertStore : StaffAlertStore {
    var since: Instant? = null
    var seen: Set<String> = emptySet()

    override fun since(): Instant? = since

    override fun seen(): Set<String> = seen

    override fun save(since: Instant, seen: Set<String>) {
        this.since = since
        this.seen = seen
    }
}

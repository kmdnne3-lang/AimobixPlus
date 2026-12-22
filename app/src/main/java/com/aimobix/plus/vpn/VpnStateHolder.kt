package com.aimobix.plus.vpn

import com.aimobix.plus.model.VpnState
import com.aimobix.plus.model.VpnStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Shared observable state between DnsVpnService and the UI layer.
 * The service is the single writer; screens collect the flows.
 */
object VpnStateHolder {

    private val _state = MutableStateFlow(VpnState.IDLE)
    val state: StateFlow<VpnState> = _state

    private val _stats = MutableStateFlow(VpnStats())
    val stats: StateFlow<VpnStats> = _stats

    /** Upstream DNS address currently used by the running tunnel. */
    private val _activeDns = MutableStateFlow("")
    val activeDns: StateFlow<String> = _activeDns

    fun updateState(state: VpnState) {
        _state.value = state
    }

    fun resetStats() {
        _stats.value = VpnStats(startedAtMillis = System.currentTimeMillis())
    }

    fun setActiveDns(dns: String) {
        _activeDns.value = dns
    }

    fun addBytes(down: Long, up: Long) {
        val s = _stats.value
        _stats.value = s.copy(bytesIn = s.bytesIn + down, bytesOut = s.bytesOut + up)
    }

    fun addQueries(queries: Long, blocked: Long) {
        val s = _stats.value
        _stats.value = s.copy(
            dnsQueries = s.dnsQueries + queries,
            blockedQueries = s.blockedQueries + blocked
        )
    }
}

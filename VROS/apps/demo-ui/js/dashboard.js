async function directDistance() {
    showError('distanceError', null);
    try {
        const params = new URLSearchParams({
            fromLat: document.getElementById('fromLat').value,
            fromLng: document.getElementById('fromLng').value,
            toLat: document.getElementById('toLat').value,
            toLng: document.getElementById('toLng').value
        });
        const result = await call('/api/v1/distance?' + params);
        pretty('distanceResult', result);
    } catch (e) {
        showError('distanceError', e);
        pretty('distanceResult', {error: e.message});
    }
}

async function workerDistance() {
    showError('distanceError', null);
    try {
        const params = new URLSearchParams({
            fromLat: document.getElementById('fromLat').value,
            fromLng: document.getElementById('fromLng').value,
            toLat: document.getElementById('toLat').value,
            toLng: document.getElementById('toLng').value
        });
        const result = await call('/api/v1/worker/distance/estimate?' + params);
        pretty('distanceResult', result);
        refreshWorkerStatus();
    } catch (e) {
        showError('distanceError', e);
        pretty('distanceResult', {error: e.message});
    }
}

async function setFault(mode) {
    try {
        const delay = Number(document.getElementById('slowDelay').value);
        const result = await call('/api/v1/distance/fault', {
            method: 'PUT',
            body: JSON.stringify({mode, slowDelayMs: Number.isFinite(delay) ? delay : null})
        });
        pretty('faultResult', result);
    } catch (e) {
        pretty('faultResult', {error: e.message});
    }
}

async function toggleResilience(enabled) {
    try {
        const status = await call('/api/v1/worker/distance/resilience/toggle?enabled=' + enabled, {method: 'POST'});
        renderWorkerStatus(status);
    } catch (e) {
        pretty('workerStatus', {error: e.message});
    }
}

async function refreshWorkerStatus() {
    try {
        renderWorkerStatus(await call('/api/v1/worker/distance/status'));
    } catch (e) {
        pretty('workerStatus', {error: e.message});
    }
}

function renderWorkerStatus(status) {
    pretty('workerStatus', status);
    const badges = document.getElementById('breakerBadges');
    badges.innerHTML = '';
    const state = status.circuitBreakerState || 'UNKNOWN';
    const stateClass = state === 'CLOSED' ? 'ok' : (state === 'OPEN' ? 'bad' : 'warn');
    badges.innerHTML = `
        <span class="tag ${stateClass}">circuit: ${state}</span>
        <span class="tag ${status.resilienceEnabled ? 'ok' : 'bad'}">resilience: ${status.resilienceEnabled ? 'ON' : 'OFF'}</span>
        <span class="tag warn">failure rate: ${status.circuitBreakerFailureRate}</span>
        <span class="tag">buffered: ${status.circuitBreakerBufferedCalls}</span>
        <span class="tag">not permitted: ${status.circuitBreakerNotPermittedCalls}</span>
        <span class="tag">retries: ${status.retryAttempts}</span>
        <span class="tag">bulkhead free: ${status.bulkheadAvailableConcurrentCalls}</span>
        <span class="tag">rate permits: ${status.rateLimiterAvailablePermissions}</span>
    `;
}

async function resetCircuit() {
    try {
        renderWorkerStatus(await call('/api/v1/worker/distance/reset', {method: 'POST'}));
    } catch (e) {
        pretty('workerStatus', {error: e.message});
    }
}

async function runFailures() {
    try {
        await setFault('ERROR');
        const count = Math.max(1, Number(document.getElementById('failureCalls').value) || 6);
        for (let i = 0; i < count; i++) {
            await call('/api/v1/worker/distance/estimate');
        }
        await refreshWorkerStatus();
    } catch (e) {
        pretty('workerStatus', {error: e.message});
        await refreshWorkerStatus();
    }
}

async function recoverCircuit() {
    try {
        await setFault('NONE');
        await new Promise(resolve => setTimeout(resolve, 5500));
        await call('/api/v1/worker/distance/estimate');
        await refreshWorkerStatus();
    } catch (e) {
        pretty('workerStatus', {error: e.message});
    }
}

async function runBurst() {
    try {
        const requests = Number(document.getElementById('burstRequests').value) || 10;
        const concurrency = Number(document.getElementById('burstConcurrency').value) || 10;
        const results = await call(`/api/v1/worker/distance/burst?requests=${requests}&concurrency=${concurrency}`, {method: 'POST'});
        pretty('burstResult', results);
        renderBurstSummary('burstSummary', results);
    } catch (e) {
        document.getElementById('burstSummary').textContent = e.message;
        pretty('burstResult', {error: e.message});
    }
}

function summarize(results) {
    const total = results.length;
    const remote = results.filter(r => r.estimate && !r.estimate.degraded).length;
    const degraded = results.filter(r => r.estimate && r.estimate.degraded).length;
    const failed = results.filter(r => r.error).length;
    const attempts = results.reduce((sum, r) => sum + (r.estimate ? r.estimate.attempts : 0), 0);
    const reasons = {};
    results.forEach(r => {
        if (r.estimate && r.estimate.degraded) {
            const key = (r.estimate.detail || 'degraded').slice(0, 90);
            reasons[key] = (reasons[key] || 0) + 1;
        }
        if (r.error) {
            reasons['ERROR: ' + r.error.slice(0, 80)] = (reasons['ERROR: ' + r.error.slice(0, 80)] || 0) + 1;
        }
    });
    return {total, remote, degraded, failed, attempts, reasons};
}

function renderBurstSummary(elementId, results) {
    const s = summarize(results);
    const reasons = Object.entries(s.reasons).map(([reason, count]) => `<div>${count} &times; ${escapeHtml(reason)}</div>`).join('');
    document.getElementById(elementId).innerHTML = `
        <div><span class="tag ok">remote: ${s.remote}</span>
        <span class="tag warn">degraded: ${s.degraded}</span>
        <span class="tag bad">failed: ${s.failed}</span>
        <span class="tag">HTTP attempts: ${s.attempts}</span></div>
        <div class="spacer"></div>${reasons}`;
}

async function runComparison() {
    const requests = Number(document.getElementById('compareRequests').value) || 10;
    const concurrency = Number(document.getElementById('compareConcurrency').value) || 10;
    const summary = document.getElementById('comparisonSummary');
    try {
        await setFault('UNAVAILABLE');
        await toggleResilience(true);
        const withResilience = await call(`/api/v1/worker/distance/burst?requests=${requests}&concurrency=${concurrency}`, {method: 'POST'});
        const withSummary = summarize(withResilience);

        await toggleResilience(false);
        let withoutSummary;
        try {
            const without = await call(`/api/v1/worker/distance/burst?requests=${requests}&concurrency=${concurrency}`, {method: 'POST'});
            withoutSummary = summarize(without);
        } catch (e) {
            withoutSummary = {
                total: requests,
                remote: 0,
                degraded: 0,
                failed: requests,
                attempts: 0,
                reasons: {['ERROR: ' + e.message]: requests}
            };
        } finally {
            await toggleResilience(true);
        }

        summary.innerHTML = `
            <table>
                <tr><th>Run</th><th>Remote OK</th><th>Degraded fallback</th><th>Failed</th><th>HTTP attempts</th></tr>
                <tr><td>Resilience ON</td><td>${withSummary.remote}</td><td>${withSummary.degraded}</td><td>${withSummary.failed}</td><td>${withSummary.attempts}</td></tr>
                <tr><td>Resilience OFF</td><td>${withoutSummary.remote}</td><td>${withoutSummary.degraded}</td><td>${withoutSummary.failed}</td><td>${withoutSummary.attempts}</td></tr>
            </table>`;
        await refreshWorkerStatus();
    } catch (e) {
        summary.textContent = e.message;
        await toggleResilience(true);
    }
}

async function refreshMetrics() {
    const grid = document.getElementById('metricsGrid');
    grid.innerHTML = '';
    const names = [
        'vros.distance.client.calls',
        'vros.distance.client.attempts',
        'vros.distance.client.latency',
        'resilience4j.circuitbreaker.calls',
        'resilience4j.circuitbreaker.state',
        'resilience4j.retry.calls',
        'resilience4j.bulkhead.available.concurrent.calls',
        'resilience4j.ratelimiter.available.permissions'
    ];
    for (const name of names) {
        try {
            const data = await call('/worker/actuator/metrics/' + encodeURIComponent(name));
            const measurements = (data.measurements || []).map(m => `${m.statistic}=${Math.round(m.value * 1000) / 1000}`).join(', ');
            const tags = (data.availableTags || []).map(t => t.tag + '=' + (t.values || []).join('|')).join(' ');
            const div = document.createElement('div');
            div.className = 'metric';
            div.innerHTML = `<div class="name">${escapeHtml(name)}</div><div class="value">${measurements || 'n/a'}</div><div class="small">${escapeHtml(tags)}</div>`;
            grid.appendChild(div);
        } catch (e) {
            const div = document.createElement('div');
            div.className = 'metric';
            div.innerHTML = `<div class="name">${escapeHtml(name)}</div><div class="small">not available</div>`;
            grid.appendChild(div);
        }
    }
}

function escapeHtml(value) {
    return String(value).replace(/[&<>"']/g, c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]));
}

refreshHealth();
refreshWorkerStatus();
refreshMetrics();
refreshDeliveryRequests();
setInterval(refreshHealth, 10000);

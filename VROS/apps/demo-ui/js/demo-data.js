async function createDeliveryRequest() {
    showError('deliveryError', null);
    try {
        const payload = {
            customerId: Number(document.getElementById('drCustomer').value),
            quantity: Number(document.getElementById('drQuantity').value),
            latitude: Number(document.getElementById('drLat').value),
            longitude: Number(document.getElementById('drLng').value),
            notes: document.getElementById('drNotes').value
        };
        await call('/api/v1/delivery-requests', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
        await refreshDeliveryRequests();
    } catch (e) {
        showError('deliveryError', e);
    }
}

async function refreshDeliveryRequests() {
    try {
        const rows = await call('/api/v1/delivery-requests');
        const table = document.getElementById('deliveryTable');
        if (!rows.length) {
            table.innerHTML = '<p class="small">No delivery requests yet.</p>';
            return;
        }
        table.innerHTML = `
            <table>
                <tr><th>ID</th><th>Customer</th><th>Qty</th><th>Coordinates</th><th>Status</th><th>Created</th><th></th></tr>
                ${rows.map(row => `
                    <tr>
                        <td>${row.id}</td>
                        <td>${row.customerId}</td>
                        <td>${row.quantity}</td>
                        <td>${row.latitude}, ${row.longitude}</td>
                        <td><span class="tag ${row.status === 'NEW' ? 'ok' : 'bad'}">${row.status}</span></td>
                        <td>${row.createdAt || ''}</td>
                        <td>${row.status === 'NEW' ? `<button onclick="cancelDeliveryRequest(${row.id})">Cancel</button>` : ''}</td>
                    </tr>`).join('')}
            </table>`;
    } catch (e) {
        showError('deliveryError', e);
    }
}

async function cancelDeliveryRequest(id) {
    showError('deliveryError', null);
    try {
        await call(`/api/v1/delivery-requests/${id}/cancel`, {method: 'POST'});
        await refreshDeliveryRequests();
    } catch (e) {
        showError('deliveryError', e);
    }
}

let lastDemoJob = null;

async function seedAndOptimize() {
    const summary = document.getElementById('demoSummary');
    summary.textContent = 'Seeding and submitting...';
    try {
        const suffix = Date.now();
        const depot = await call('/api/v1/depots', {
            method: 'POST',
            body: JSON.stringify({name: 'Demo depot ' + suffix, lat: 44.4268, lng: 26.1025})
        });
        const customer = await call('/api/v1/customers', {
            method: 'POST',
            body: JSON.stringify({
                name: 'Demo customer ' + suffix,
                email: 'demo-' + suffix + '@vros.local',
                lat: 44.45,
                lng: 26.10
            })
        });
        const vehicle = await call('/api/v1/vehicles', {
            method: 'POST',
            body: JSON.stringify({
                name: 'Demo van ' + suffix,
                capacity: 100,
                available: true,
                depotId: depot.id
            })
        });
        const delivery = await call('/api/v1/deliveries', {
            method: 'POST',
            body: JSON.stringify({customerId: customer.id, quantity: 10})
        });
        const scenario = await call('/api/v1/scenarios', {
            method: 'POST',
            body: JSON.stringify({
                name: 'Demo scenario ' + suffix,
                vehicleIds: [vehicle.id],
                deliveryIds: [delivery.id]
            })
        });
        const job = await call('/api/v1/optimization/jobs', {
            method: 'POST',
            body: JSON.stringify({scenarioId: scenario.id})
        });
        lastDemoJob = job.jobId;
        summary.innerHTML = `scenario <b>${scenario.id}</b> &middot; job <b>${job.jobId}</b> &middot; status <b>${job.status}</b>`;
        pretty('demoResult', job);
        pollDemoJob(job.jobId, 0);
    } catch (e) {
        summary.textContent = e.message;
        pretty('demoResult', {error: e.message});
    }
}

async function refreshDemoState() {
    if (!lastDemoJob) {
        document.getElementById('demoSummary').textContent = 'No job submitted yet.';
        return;
    }
    await pollDemoJob(lastDemoJob, 0, true);
}

async function pollDemoJob(jobId, attempt, manual = false) {
    try {
        const job = await call('/api/v1/optimization/jobs/' + jobId);
        const summary = document.getElementById('demoSummary');
        summary.innerHTML = `job <b>${job.jobId}</b> &middot; scenario <b>${job.scenarioId}</b> &middot; status <b>${job.status}</b> &middot; progress <b>${job.progress}%</b>`;
        pretty('demoResult', job);
        if (job.status === 'COMPLETED') {
            const solution = await call('/api/v1/optimization/jobs/' + jobId + '/solution');
            pretty('demoResult', solution);
            return;
        }
        if (job.status === 'FAILED' || job.status === 'SUBMISSION_FAILED') {
            return;
        }
        if (!manual && attempt < 30) {
            setTimeout(() => pollDemoJob(jobId, attempt + 1), 1000);
        }
    } catch (e) {
        pretty('demoResult', {error: e.message});
    }
}

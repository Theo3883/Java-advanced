const HEALTH = [
    {name: 'api-gateway', url: '/health/gateway'},
    {name: 'identity-service', url: '/health/identity'},
    {name: 'customer-service', url: '/health/customer'},
    {name: 'fleet-service', url: '/health/fleet'},
    {name: 'delivery-service', url: '/health/delivery'},
    {name: 'scenario-service', url: '/health/scenario'},
    {name: 'optimization-service', url: '/health/optimization'},
    {name: 'optimization-worker', url: '/health/worker'},
    {name: 'distance-service', url: '/health/distance'},
    {name: 'notification-service', url: '/health/notification'},
    {name: 'demo-ui', url: '/'}
];

async function call(url, options = {}) {
    const response = await fetch(url, {
        headers: {'Content-Type': 'application/json', ...(options.headers || {})},
        ...options
    });
    const text = await response.text();
    let body;
    try { body = text ? JSON.parse(text) : null; } catch (e) { body = text; }
    if (!response.ok) {
        const message = body && body.detail ? body.detail : (typeof body === 'string' ? body : JSON.stringify(body));
        throw new Error(response.status + ' ' + response.statusText + ': ' + message);
    }
    return body;
}

function showError(id, error) {
    const element = document.getElementById(id);
    element.textContent = error ? error.message : '';
    element.classList.toggle('show', !!error);
}

function pretty(elementId, value) {
    document.getElementById(elementId).textContent = JSON.stringify(value, null, 2);
}

async function refreshHealth() {
    const grid = document.getElementById('healthGrid');
    grid.innerHTML = '';
    for (const service of HEALTH) {
        const pill = document.createElement('div');
        pill.className = 'pill';
        const dot = document.createElement('span');
        dot.className = 'dot';
        const label = document.createElement('span');
        label.textContent = service.name + ': checking';
        pill.append(dot, label);
        grid.appendChild(pill);
        try {
            const response = await fetch(service.url, {cache: 'no-store'});
            const up = response.ok;
            dot.classList.add(up ? 'up' : 'down');
            label.textContent = service.name + ': ' + (up ? 'UP' : 'DOWN (' + response.status + ')');
        } catch (e) {
            dot.classList.add('down');
            label.textContent = service.name + ': unreachable';
        }
    }
}

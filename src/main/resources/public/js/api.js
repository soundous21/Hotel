// Talks to the Java backend. Every call returns the JSON answer, or throws an Error with the server's message.
const API = {
    async request(method, url, data) {
        const options = { method, credentials: 'same-origin' };
        if (method === 'POST') {
            options.headers = { 'Content-Type': 'application/x-www-form-urlencoded' };
            options.body = new URLSearchParams(data || {}).toString();
        }
        const response = await fetch(url, options);
        const body = await response.json().catch(() => ({}));
        if (!response.ok) {
            throw new Error(body.error || 'Request failed (' + response.status + ')');
        }
        return body;
    },
    get(url) { return this.request('GET', url); },
    post(url, data) { return this.request('POST', url, data); }
};

export async function request(path, options = {}) {
    const response = await fetch(path, {
        ...options,
        signal: options.signal
            ? AbortSignal.any([options.signal, AbortSignal.timeout(8000)])
            : AbortSignal.timeout(8000),
        headers: {
            Accept: 'application/json',
            ...(options.body ? { 'Content-Type': 'application/json' } : {}),
            ...options.headers,
        },
    });
    const data = await response.json().catch(() => null);
    if (!response.ok) {
        const error = new Error(data?.message ?? data?.detail ?? `The request failed (HTTP ${response.status}).`);
        error.status = response.status;
        throw error;
    }
    return data;
}

export function post(path, data, options = {}) {
    return request(path, { ...options, method: 'POST', body: JSON.stringify(data) });
}

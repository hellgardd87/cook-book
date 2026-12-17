export async function request(url, options) {
    const response = await fetch(url, options);
    if (!response.ok) {
        const problem = await response.json().catch(() => null);
        throw new Error(problem?.errors?.[0]?.message ?? problem?.detail ?? "Попробуй ещё раз.");
    }
    return response;
}

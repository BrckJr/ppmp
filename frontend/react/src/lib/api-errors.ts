/** Backend errors are either a plain text message or a bean validation violation list. */
export function apiErrorMessage(error: unknown, fallback: string): string {
  if (typeof error === "string" && error.trim() && error.length < 300 && !error.trim().startsWith("<")) return error;
  if (error && typeof error === "object") {
    if ("violations" in error) {
      const violations = (error as { violations?: { message?: string }[] }).violations;
      const messages = (violations ?? []).map((v) => v.message).filter(Boolean);
      if (messages.length > 0) return messages.join(", ");
    }
    if ("response" in error) {
      // axios error: the body may be a string message or a violation list
      return apiErrorMessage((error as { response?: { data?: unknown } }).response?.data, fallback);
    }
  }
  return fallback;
}

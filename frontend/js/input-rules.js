// Whitespace rules for sign-up, login and forgot-password: the same rules as the backend
// (User Service, dto/WhitespaceChecks). The browser checks them first so the user sees the
// message before anything is sent; the backend checks again anyway.
// Values are never trimmed or changed: a value that breaks a rule is rejected.

// Words separated by single spaces: "John Smith" yes; " John", "John ", "John  Smith" no.
// (\S = any character that is not whitespace, so a tab between words is refused too.)
const NAME_PATTERN = /^\S+( \S+)*$/;

export const NAME_MESSAGE = 'Name can only have single spaces between words, none at the start or end.';

export function isValidName(name) {
	return NAME_PATTERN.test(name);
}

// True if the value has a space, tab or any other whitespace character anywhere
export function hasWhitespace(value) {
	return /\s/.test(value);
}

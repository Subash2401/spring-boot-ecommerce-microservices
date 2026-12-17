// Same rules as User Service's WhitespaceChecks; values are never trimmed

const NAME_PATTERN = /^\S+( \S+)*$/;

export const NAME_MESSAGE = 'Name can only have single spaces between words, none at the start or end.';

export function isValidName(name) {
	return NAME_PATTERN.test(name);
}

export function hasWhitespace(value) {
	return /\s/.test(value);
}

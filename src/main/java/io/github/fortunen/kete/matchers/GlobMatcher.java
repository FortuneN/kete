package io.github.fortunen.kete.matchers;

import java.util.Locale;

import com.hrakaroo.glob.GlobPattern;
import com.hrakaroo.glob.MatchingEngine;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Matcher;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@Component(name = "glob")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class GlobMatcher extends Matcher {

	private MatchingEngine matcher;

	@Override
	public void initialize() {

		ValidationUtils.requireNonNull(pattern, "pattern is required");

		// the library ignores case by the rules of the server's language, and in Turkish "i" and "I" are different letters

		matcher = GlobPattern.compile(pattern.toUpperCase(Locale.ROOT), '*', '?', GlobPattern.CASE_INSENSITIVE | GlobPattern.HANDLE_ESCAPES);
	}

	@Override
	public boolean matches(String eventType) {

		ValidationUtils.requireNonNull(eventType, "eventType is required");
		ValidationUtils.requireNonNull(matcher, "matcher is required");

		return matcher.matches(eventType.toUpperCase(Locale.ROOT));
	}
}

package com.osrsgoals;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A new pet: the game's pet line, then its name within five ticks from the untradeable drop or collection log line
 * (as Dink reads it, BSD-2). No name in time, or a pet already owned ("would have been"), sends nothing. */
final class PetWatch
{
	static final Pattern PET = Pattern.compile("You (?:have a funny feeling like you|feel something weird sneaking).*");
	static final Pattern UNTRADEABLE = Pattern.compile("Untradeable drop: (.+)");
	static final int WAIT = 5;

	/** Pets by name, as Dink keeps them (BSD-2); any "Pet ..." counts too. */
	static final java.util.Set<String> PETS = java.util.Set.of("abyssal orphan", "abyssal protector", "baby chinchompa", "baby mole", "baron", "beef", "bran", "butch", "beaver", "bloodhound", "callisto cub", "chompy chick", "dom", "giant squirrel", "hellpuppy", "herbi", "heron", "huberte", "ikkle hydra", "jal-nib-rek", "kalphite princess", "lil' creator", "lil' zik", "lil'viathan", "little nightmare", "maggot marquess", "moxi", "muphin", "nexling", "nid", "noon", "olmlet", "pet chaos elemental", "pet dagannoth prime", "pet dagannoth rex", "pet dagannoth supreme", "pet dark core", "pet general graardor", "pet k'ril tsutsaroth", "pet kraken", "pet penance queen", "pet smoke devil", "pet snakeling", "pet zilyana", "phoenix", "prince black dragon", "quetzin", "rift guardian", "rock golem", "rocky", "scorpia's offspring", "scurry", "skotos", "smolcano", "smol heredit", "soup", "sraracha", "tangleroot", "tiny tempor", "tumeken's guardian", "tzrek-jad", "venenatis spiderling", "vet'ion jr.", "vorki", "wisp", "yami", "youngllef");

	private int primedAt = -1;
	private boolean duplicate;

	static boolean isPet(String name)
	{
		return name != null && (name.startsWith("Pet ") || PETS.contains(name.toLowerCase(java.util.Locale.ROOT)));
	}

	/** A name the game gave (untradeable drop, collection log line or popup) at this tick: the pet's name when it
	 * completes a new pet, else null. A name that isn't a pet leaves it waiting. */
	synchronized String named(String name, int tick)
	{
		if (primedAt < 0 || name == null)
		{
			return null;
		}
		if (tick - primedAt > WAIT)
		{
			primedAt = -1;
			return null;
		}
		if (!isPet(name))
		{
			return null;
		}
		primedAt = -1;
		return duplicate ? null : name;
	}

	/** A game message (tags removed) at this tick: the pet's name when it completes a new pet, else null. */
	synchronized String message(String text, int tick)
	{
		if (PET.matcher(text).matches())
		{
			primedAt = tick;
			duplicate = text.contains("would have been");
			return null;
		}
		Matcher m = UNTRADEABLE.matcher(text);
		return named(m.matches() ? m.group(1).trim() : LogItems.name(text), tick);
	}
}

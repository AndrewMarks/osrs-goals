package com.osrsgoals;

import com.google.gson.annotations.SerializedName;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** Deaths, trades and Grand Exchange offers as the contract has them: only the player's own items, never another
 * player's name. Kept by the app, shown to no one until a tool uses them. */
final class Money
{
	/** Regions where a death loses nothing real (minigame gear, raids, a house; as Dink's table has them, BSD-2). */
	private static final Set<Integer> SAFE = Set.of(
		7508, 7509, 10322,                                                     // Barbarian Assault
		9520, 9620,                                                             // Castle Wars
		12621, 12622, 12623, 13130, 13131, 13133, 13134, 13135, 13386, 13387, 13390, 13641, 13642, 13643, 13644,
		13645, 13646, 13647, 13899, 13900, 14155, 14156,                        // Clan Wars
		12889, 13136, 13137, 13138, 13139, 13140, 13141, 13145, 13393, 13394, 13395, 13396, 13397, 13401,   // Chambers
		7512, 7768, 12127,                                                      // the Gauntlet
		13658, 13659, 13660, 13914, 13915, 13916, 13918, 13919, 13920, 14174, 14175, 14176, 14430, 14431, 14432,   // LMS
		7257, 7534, 7535, 7790, 7791, 8046, 8047, 8302, 8303,                   // a house
		8493, 8748, 8749, 9005,                                                 // Soul Wars
		14160, 14162, 14164, 14674, 14676, 15184, 15186, 15188, 15696, 15698, 15700,   // Tombs of Amascut
		12611, 12612, 12613, 12867, 12869, 13122, 13123, 13125, 13379,          // Theatre of Blood
		9033,                                                                   // Nightmare Zone (its potions vanish)
		13462,                                                                  // the Creature Graveyard
		9551, 9552,                                                             // the Fight Caves and the Fight Pit
		9043,                                                                   // the Inferno and the Jad challenges
		6997);                                                                  // a clan hall

	private Money()
	{
	}

	/** At most 100 stacks a list, as the app takes them. */
	static List<Stack> cap(List<Stack> stacks)
	{
		return List.copyOf(stacks.size() > 100 ? stacks.subList(0, 100) : stacks);
	}

	/** A container's stacks as {id, qty}, noted counted as the item, one per id. */
	static List<Stack> stacks(Map<Integer, Integer> counts)
	{
		List<Stack> out = new ArrayList<>();
		new TreeMap<>(counts).forEach((id, qty) ->
		{
			if (id > 0 && qty > 0)
			{
				out.add(new Stack(id, qty));
			}
		});
		return out;
	}

	static boolean safe(int region)
	{
		return SAFE.contains(region);
	}

	static String at(long millis)
	{
		return Instant.ofEpochMilli(millis).truncatedTo(ChronoUnit.SECONDS).toString();
	}

	/** What left: each item whose count went down between before and after, by how much, in id order. */
	static List<Stack> lost(Map<Integer, Integer> before, Map<Integer, Integer> after)
	{
		List<Stack> out = new ArrayList<>();
		new TreeMap<>(before).forEach((id, had) ->
		{
			int gone = had - after.getOrDefault(id, 0);
			if (id > 0 && gone > 0)
			{
				out.add(new Stack(id, gone));
			}
		});
		return out;
	}

	static final class Stack
	{
		final int id;
		final int qty;

		Stack(int id, int qty)
		{
			this.id = id;
			this.qty = qty;
		}

		@Override
		public boolean equals(Object o)
		{
			return o instanceof Stack && id == ((Stack) o).id && qty == ((Stack) o).qty;
		}

		@Override
		public int hashCode()
		{
			return Objects.hash(id, qty);
		}

		@Override
		public String toString()
		{
			return id + "x" + qty;
		}
	}

	static final class Death
	{
		final String id;
		final String at;
		@SerializedName("items_lost")
		final List<Stack> itemsLost;

		Death(String id, long at, List<Stack> itemsLost)
		{
			this.id = id;
			this.at = Money.at(at);
			this.itemsLost = cap(itemsLost);
		}
	}

	static final class Trade
	{
		final String id;
		final String at;
		final List<Stack> given;
		final List<Stack> received;

		Trade(String id, long at, List<Stack> given, List<Stack> received)
		{
			this.id = id;
			this.at = Money.at(at);
			this.given = cap(given);
			this.received = cap(received);
		}
	}

	static final class Ge
	{
		final String id;
		final String at;
		final int slot;
		final int item;
		final int qty;
		final long price;
		final long spent;
		final int filled;
		final String state;

		Ge(String id, long at, int slot, int item, int qty, long price, long spent, int filled, String state)
		{
			this.id = id;
			this.at = Money.at(at);
			this.slot = slot;
			this.item = item;
			this.qty = qty;
			this.price = price;
			this.spent = spent;
			this.filled = filled;
			this.state = state;
		}
	}

	/** Which offer changes go: never one already sent (the login replay, a hop), and a buy or sell filling bit by bit at
	 * most once a minute per slot (the newest, when the minute is up). */
	static final class GeWatch
	{
		static final long PROGRESS = 60_000;

		static final class Offer
		{
			final int slot;
			final int item;
			final int qty;
			final long price;
			final long spent;
			final int filled;
			final String state;

			Offer(int slot, int item, int qty, long price, long spent, int filled, String state)
			{
				this.slot = slot;
				this.item = item;
				this.qty = qty;
				this.price = price;
				this.spent = spent;
				this.filled = filled;
				this.state = state;
			}

			boolean sameOrder(Offer o)
			{
				return o != null && item == o.item && qty == o.qty && price == o.price && Objects.equals(state, o.state);
			}

			@Override
			public boolean equals(Object o)
			{
				return o instanceof Offer && sameOrder((Offer) o) && slot == ((Offer) o).slot && spent == ((Offer) o).spent
					&& filled == ((Offer) o).filled;
			}

			@Override
			public int hashCode()
			{
				return Objects.hash(slot, item, qty, price, spent, filled, state);
			}
		}

		private final Map<Integer, Offer> sent = new HashMap<>();
		private final Map<Integer, Long> sentAt = new HashMap<>();
		private final Map<Integer, Offer> held = new HashMap<>();

		/** Whether this change goes now (it's then recorded as sent). */
		synchronized boolean changed(int slot, int item, int qty, long price, long spent, int filled, String state, long now)
		{
			Offer o = new Offer(slot, item, qty, price, spent, filled, state);
			Offer was = sent.get(slot);
			if (was == null && "EMPTY".equals(state))
			{
				sent.put(slot, o);                            // an empty slot with no history isn't news
				return false;
			}
			if (o.equals(was))
			{
				held.remove(slot);
				return false;
			}
			boolean progress = ("BUYING".equals(state) || "SELLING".equals(state)) && o.sameOrder(was);
			if (progress && now - sentAt.getOrDefault(slot, Long.MIN_VALUE / 2) < PROGRESS)
			{
				held.put(slot, o);
				return false;
			}
			sent.put(slot, o);
			sentAt.put(slot, now);
			held.remove(slot);
			return true;
		}

		/** The newest held progress for each slot whose minute is up; recorded as sent. */
		synchronized List<Offer> held(long now)
		{
			List<Offer> out = new ArrayList<>();
			for (Map.Entry<Integer, Offer> e : new HashMap<>(held).entrySet())
			{
				if (now - sentAt.getOrDefault(e.getKey(), Long.MIN_VALUE / 2) >= PROGRESS)
				{
					out.add(e.getValue());
					sent.put(e.getKey(), e.getValue());
					sentAt.put(e.getKey(), now);
					held.remove(e.getKey());
				}
			}
			return out;
		}

		/** Another account, or the plugin stopping: nothing sent or held carries over. */
		synchronized void clear()
		{
			sent.clear();
			sentAt.clear();
			held.clear();
		}

		synchronized Map<Integer, Offer> sent()
		{
			return new HashMap<>(sent);
		}

		synchronized void restore(Map<Integer, Offer> was)
		{
			if (was != null)
			{
				sent.putAll(was);
			}
		}
	}
}

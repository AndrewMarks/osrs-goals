package com.osrsgoals;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.GameState;
import net.runelite.api.Quest;
import net.runelite.api.ScriptID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GrandExchangeOfferChanged;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.FontID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.plugins.slayer.SlayerConfig;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.http.api.item.ItemPrice;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

@Slf4j
@PluginDescriptor(
	name = "OSRS Goals",
	description = "Your OSRS Goals board's next steps and your friends' Feed, with fireworks for their milestones",
	tags = {"goals", "friends", "feed", "fireworks"}
)
public class OsrsGoalsPlugin extends Plugin
{
	static final String OFF = "Turn on Connect to OSRS Goals in this plugin's settings, then paste your plugin link. It's on your board in OSRS Goals, under Connect RuneLite.";
	static final String NO_LINK = "Paste your plugin link into this plugin's settings. It's on your board in OSRS Goals, under Connect RuneLite.";
	private static final long MOST_BYTES = 1 << 20;
	static final String BAD_LINK = "That isn't an OSRS Goals plugin link. Copy it again from Connect RuneLite on your board.";
	static final String GONE = "This link was cancelled. Copy the new one from Connect RuneLite on your board.";
	static final String OFFLINE = "Couldn't reach OSRS Goals. Trying again in a minute.";

	@Inject
	private Client client;

	@Inject
	private OsrsGoalsConfig config;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private FireworksOverlay overlay;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private OkHttpClient http;

	@Inject
	private Gson gson;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private SkillIconManager skillIcons;

	@Inject
	private FocusStrip strip;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ClientThread clientThread;

	private final Celebrations celebrations = new Celebrations();
	private final ConcurrentLinkedQueue<String> chat = new ConcurrentLinkedQueue<>();
	private OsrsGoalsPanel panel;
	private NavigationButton button;
	private ScheduledFuture<?> poll;
	private final AtomicInteger generation = new AtomicInteger();          // a read from before a stop or a new link is dropped
	private final AtomicReference<Call> inFlight = new AtomicReference<>();
	private final Map<Skill, Integer> xp = new ConcurrentHashMap<>();   // the player's live XP, for the focus strip
	private volatile PanelData last;
	private volatile String lastLink;                                   // the link the last read was for
	private final Holdings holdings = new Holdings();                    // bank as last seen and inventory, counted locally
	private volatile String player;                                     // who is logged in, read on the client thread
	private final AtomicBoolean panelPending = new AtomicBoolean();
	private static final MediaType JSON = MediaType.parse("application/json");
	private SyncSender sender;
	private OkHttpClient direct;                                        // never follows a redirect: no URL from a reply
	private long lastCadence;                                           // client thread: when login or the hour last ran
	private long lastRead;                                              // client thread: Update's last board read
	private long lastUpdate;                                            // client thread: the Update button, once a minute
	private volatile Drops drops = new Drops();                           // every drop since the last kept send
	private long dropsKept;                                             // client thread: when they were last saved
	private boolean dropsDirty;                                         // client thread: some not saved yet
	private volatile Map<String, String> picks = Map.of();              // goal key → the open step the player follows
	private final Storages storages = new Storages();                   // the bank, storages and gear: what's due
	private volatile Events events = new Events();                      // news waiting to go, within seconds
	private boolean eventsDirty;                                        // client thread: some not saved yet
	private long eventsKept;
	private final LevelWatch levelWatch = new LevelWatch();
	private final DiaryWatch diaryWatch = new DiaryWatch();
	private final QuestWatch questWatch = new QuestWatch();
	private final PetWatch petWatch = new PetWatch();
	private int warmTicks;                                              // ticks since login or a hop; news waits 16
	private boolean warmed;
	private boolean questsDue;
	private boolean logPopup;                                           // the game's "Collection log" popup started
	private final Set<String> logged = new HashSet<>();                 // log items sent this session, by name
	private final ArrayDeque<long[]> recentItems = new ArrayDeque<>();  // [id, ms] of drops, to name log items
	private static final int WARM_UP = 16;
	private final LogItems.Pending pendingLogs = new LogItems.Pending();
	private final LogSync logSync = new LogSync();                      // the collection log, read on the player's click
	private volatile Outbox outbox = new Outbox();                      // deaths, trades and GE offers waiting to go
	private boolean outboxDirty;
	private long outboxKept;
	private final Money.GeWatch geWatch = new Money.GeWatch();
	private Map<Integer, Integer> deathBefore;                          // client thread: what the player held at death
	private long deathAt;
	private int deathTick = -1;
	private Map<Integer, Integer> tradeGiven;                           // client thread: the confirmed offer, both sides
	private Map<Integer, Integer> tradeReceived;
	private boolean tradeClosing;
	private boolean bankDirty;                                          // client thread: the bank changed since kept
	private final List<Object[]> geReplay = new ArrayList<>();          // client thread: offers seen before the account is known
	private final List<Widget> logButton = new ArrayList<>();           // client thread: our button in the log
	private static final int LOG_SETUP = 7797;                          // the game's collection log setup script
	private static final int LOG_ITEM = 4100;                           // lists one obtained item while searching
	private static final int LOG_REDRAW = 2240;                         // back to the log's normal view
	private boolean potionsDue;                                         // client thread: read potion storage next tick
	private Set<Integer> potionVars;                                    // the variables the potion store shows
	private static final int[] POUCH_TYPES = {VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2,
		VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_TYPE_6};
	private static final int[] POUCH_QTYS = {VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2,
		VarbitID.RUNE_POUCH_QUANTITY_3, VarbitID.RUNE_POUCH_QUANTITY_4, VarbitID.RUNE_POUCH_QUANTITY_5,
		VarbitID.RUNE_POUCH_QUANTITY_6};
	private volatile String profileKey;                                 // the logged-in account's settings profile
	private int ticksSinceLogin;
	private boolean loginSent;

	@Override
	protected void startUp()
	{
		panel = new OsrsGoalsPanel(skillIcons, this::focusOn, null);
		SwingUtilities.invokeLater(() -> panel.setLoggedIn(false));   // until an account's first tick
		String focus = config.focus();
		SwingUtilities.invokeLater(() -> panel.setFocus(focus));      // empty: the top goal; "none": nothing
		picks = readPicks();
		Map<String, String> followed = picks;
		SwingUtilities.invokeLater(() -> panel.setPicks(followed));
		panel.onPick(this::follow);
		BufferedImage icon = ImageUtil.loadImageResource(getClass(), "icon.png");
		button = NavigationButton.builder().tooltip("OSRS Goals").icon(icon).priority(7).panel(panel).build();
		clientToolbar.addNavigation(button);
		overlayManager.add(overlay);
		strip.addMenuEntry(MenuAction.RUNELITE_OVERLAY, "Clear", "focus", e -> focusOn(null));
		overlayManager.add(strip);
		celebrations.reset();
		generation.incrementAndGet();
		direct = http.newBuilder().followRedirects(false).followSslRedirects(false)
			.cache(null).callTimeout(30, TimeUnit.SECONDS).build();             // a link never lands in a disk cache
		sender = new SyncSender(gson, (url, json, onCode, onFailure) ->
			direct.newCall(new Request.Builder().url(url).post(RequestBody.create(JSON, json)).build()).enqueue(new Callback()
			{
				@Override
				public void onFailure(Call c, IOException e)
				{
					log.debug("OSRS Goals couldn't send", e);
					onFailure.run();
				}

				@Override
				public void onResponse(Call c, Response response)
				{
					try (Response r = response)
					{
						onCode.accept(r.code());
					}
				}
			}));
		panel.onUpdate(() -> clientThread.invoke(this::update));
		poll = executor.scheduleWithFixedDelay(this::refresh, 0, 60, TimeUnit.SECONDS);
	}

	/** The panel's Update button: send the account now, at most once a minute. On the client thread. */
	private void update()
	{
		long now = System.currentTimeMillis();
		if (SendGate.mayRead(now, lastRead))
		{
			lastRead = now;
			executor.execute(this::refresh);                 // the board again too, so a change on the web shows now
		}
		if (!SendGate.mayUpdate(now, lastUpdate))
		{
			return;
		}
		wantGear();
		wantKills();
		if (sendAccount())
		{
			lastUpdate = now;                                // only a send that went counts against the minute
		}
	}

	/** The account send: the account's own values under its switch, every drop since the last kept send under the kills
	 * switch. On the client thread; nothing unless Connect is on and the link is the logged-in account's own. */
	private boolean sendAccount()
	{
		String me = player;
		String link = SendGate.linkToSend(last, lastLink, config.link(), me);
		if (!config.connect() || link == null || !config.sendAccount() && !config.sendKills())
		{
			return false;
		}
		long now = System.currentTimeMillis();
		Drops batch = drops;                                              // this account's, even if another logs in
		String key = profileKey;
		List<Drops.Drop> carried = config.sendKills() ? Drops.fit(batch.waiting(now), gson, Drops.BUDGET) : List.of();
		Map<String, Object> body = AccountBody.body(config.sendAccount() ? accountFields() : null, carried);
		if (body == null)
		{
			return false;
		}
		sender.send(link, "account", Instant.ofEpochMilli(now), me.replace('\u00A0', ' '),
			RuneScapeProfileType.getCurrent(client).name(), body, now, state ->
			{
				if (Drops.ends(state) && !carried.isEmpty())
				{
					if (state != SendState.OK)
					{
						log.debug("{} drops set aside after {}", carried.size(), state);
					}
					clientThread.invoke(() ->
					{
						batch.kept(carried);
						keepDrops(batch, key);
					});
				}
				sent(state, now);
			});
		return true;
	}

	/** The account's own values, read from the game on the client thread. */
	private Map<String, Object> accountFields()
	{
		Map<String, Object> f = new LinkedHashMap<>();
		Map<String, Integer> levels = new LinkedHashMap<>();
		Map<String, Integer> xps = new LinkedHashMap<>();
		for (Skill skill : Skill.values())
		{
			if (skill != Skill.OVERALL)
			{
				levels.put(skill.getName(), client.getRealSkillLevel(skill));
				xps.put(skill.getName(), client.getSkillExperience(skill));
			}
		}
		f.put("levels", levels);
		f.put("xp", xps);
		Map<String, String> quests = new LinkedHashMap<>();
		for (Quest q : Quest.values())
		{
			quests.put(q.getName(), q.getState(client).name());
		}
		f.put("quests", quests);
		f.put("qp", client.getVarpValue(VarPlayerID.QP));
		Map<AccountBody.Diary, Integer> diaryValues = new HashMap<>();
		for (AccountBody.Diary d : AccountBody.DIARIES)
		{
			diaryValues.put(d, client.getVarbitValue(d.varbit));
		}
		f.put("diaries", AccountBody.diaries(diaryValues));
		int[] ca = new int[AccountBody.CA_VARPS.length];
		for (int i = 0; i < ca.length; i++)
		{
			ca[i] = client.getVarpValue(AccountBody.CA_VARPS[i]);
		}
		f.put("combat_achievements", Map.of("points", client.getVarbitValue(VarbitID.CA_POINTS), "done", AccountBody.caDone(ca)));
		Map<String, Object> slayer = new LinkedHashMap<>();
		String task = configManager.getRSProfileConfiguration(SlayerConfig.GROUP_NAME, SlayerConfig.TASK_NAME_KEY);
		if (task != null && !task.isEmpty())
		{
			slayer.put("task", task);                                    // RuneLite's Slayer plugin's own, read only
		}
		slayer.put("left", client.getVarpValue(VarPlayerID.SLAYER_COUNT));
		slayer.put("points", client.getVarbitValue(VarbitID.SLAYER_POINTS));
		slayer.put("streak", client.getVarbitValue(VarbitID.SLAYER_TASKS_COMPLETED));
		f.put("slayer", slayer);
		Map<String, Integer> minigames = new LinkedHashMap<>();
		minigames.put("kudos", client.getVarbitValue(VarbitID.VM_KUDOS));
		minigames.put("soul_wars_zeal", client.getVarpValue(VarPlayerID.SOUL_WARS_ZEAL_TOKENS));   // the spendable ones
		minigames.put("nmz_points", client.getVarpValue(VarPlayerID.NZONE_REWARDPOINTS));
		minigames.put("tithe_farm_points", client.getVarbitValue(VarbitID.HOSIDIUS_TITHE_REWARDPOINTS));
		minigames.put("giants_foundry_reputation", client.getVarpValue(VarPlayerID.GIANTS_FOUNDRY_REWARD_SHOP_POINTS));
		f.put("minigames", minigames);
		Map<String, Object> log = AccountBody.logCount(client.getVarpValue(VarPlayerID.COLLECTION_COUNT),
			client.getVarpValue(VarPlayerID.COLLECTION_COUNT_MAX));
		if (log != null)
		{
			f.put("log_count", log);
		}
		return f;
	}

	@Subscribe
	public void onNpcLootReceived(NpcLootReceived event)
	{
		if (event.getNpc() != null && LootRoute.fromNpcLoot(event.getNpc().getId()))
		{
			keepDrop(event.getNpc().getName(), event.getItems());
		}
	}

	@Subscribe
	public void onServerNpcLoot(ServerNpcLoot event)
	{
		if (event.getComposition() != null
			&& LootRoute.fromServerLoot(event.getComposition().getId(), event.getComposition().getName()))
		{
			keepDrop(event.getComposition().getName(), event.getItems());
		}
	}

	@Subscribe
	public void onLootReceived(LootReceived event)
	{
		if (LootRoute.fromLootReceived(event.getType(), event.getName()))  // never a player killed
		{
			keepDrop(event.getName(), event.getItems());
		}
	}

	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		keepDrops();                                      // RuneLite saves settings after this
		keepEvents();
		keepMoney();
	}

	/** A drop, kept for the next account send under the kills switch. On the client thread. */
	private void keepDrop(String source, Collection<ItemStack> stacks)
	{
		boolean kills = config.sendKills();
		boolean news = readingNews();
		if (!config.connect() || !kills && !news || player == null || stacks == null || stacks.isEmpty())
		{
			return;
		}
		long now = System.currentTimeMillis();
		recentItems.removeIf(r -> now - r[1] > 30_000);
		List<Drops.Item> items = new ArrayList<>();
		for (ItemStack s : stacks)
		{
			int id = itemManager.canonicalize(s.getId());
			items.add(new Drops.Item(id, s.getQuantity(), (long) itemManager.getItemPrice(id) * s.getQuantity()));
			recentItems.addLast(new long[]{id, now});
		}
		if (kills)
		{
			drops.add(source, now, items);
			dropsDirty = true;                            // saved within a minute by the tick
		}
		Events.Event big = news ? Events.bigDrop(source, items, now) : null;
		if (big != null)
		{
			addEvent(big);
		}
	}

	/** Whether news is read and sent: Connect and "My news as it happens" on, logged in. */
	private boolean readingNews()
	{
		return config.connect() && config.sendNews() && player != null;
	}

	private void addEvent(Events.Event e)
	{
		events.add(e);
		eventsDirty = true;
	}

	/** The warm-up after login or a hop: every level, diary tier and quest as it stands, so only changes are news. */
	private void warmNews()
	{
		Map<Skill, Integer> lv = new EnumMap<>(Skill.class);
		for (Skill skill : Skill.values())
		{
			if (skill != Skill.OVERALL)
			{
				lv.put(skill, client.getRealSkillLevel(skill));
			}
		}
		levelWatch.warm(lv);
		Map<AccountBody.Diary, Integer> dv = new HashMap<>();
		for (AccountBody.Diary d : AccountBody.DIARIES)
		{
			dv.put(d, client.getVarbitValue(d.varbit));
		}
		diaryWatch.warm(dv);
		questWatch.warm(questStates());
		warmed = true;
	}

	private void resetNews()
	{
		levelWatch.reset();
		diaryWatch.reset();
		questWatch.reset();
		warmed = false;
		warmTicks = 0;
		questsDue = false;
	}

	private Map<String, String> questStates()
	{
		Map<String, String> m = new HashMap<>();
		for (Quest q : Quest.values())
		{
			m.put(q.getName(), q.getState(client).name());
		}
		return m;
	}

	/** A new collection log item's id: from a drop in the last 30 seconds, then what the player holds or wears, then RuneLite's
	 * price index (tradeable items only); null when none has that name. On the client thread. */
	private Integer logItemId(String name)
	{
		long now = System.currentTimeMillis();
		recentItems.removeIf(r -> now - r[1] > 30_000);
		Map<Integer, String> names = new LinkedHashMap<>();
		for (long[] r : recentItems)
		{
			names.putIfAbsent((int) r[0], itemManager.getItemComposition((int) r[0]).getName());
		}
		Integer id = LogItems.pick(name, names);
		if (id != null)
		{
			return id;
		}
		names.clear();
		for (int container : new int[]{InventoryID.INV, InventoryID.WORN})
		{
			ItemContainer c = client.getItemContainer(container);
			for (Item item : c == null ? new Item[0] : c.getItems())
			{
				if (item != null && item.getId() > 0)
				{
					int canonical = itemManager.canonicalize(item.getId());
					names.putIfAbsent(canonical, itemManager.getItemComposition(canonical).getName());
				}
			}
		}
		id = LogItems.pick(name, names);
		if (id != null)
		{
			return id;
		}
		names.clear();
		for (ItemPrice p : itemManager.search(name))
		{
			names.putIfAbsent(p.getId(), p.getName());
		}
		return LogItems.pick(name, names);
	}

	/** A new log item's name, looked up from the next tick (its drop is posted later in this one). */
	private void logItem(String name)
	{
		if (name != null && !name.isEmpty() && readingNews() && !logged.contains(name.toLowerCase(java.util.Locale.ROOT)))
		{
			pendingLogs.add(name, client.getTickCount());     // the chat line and the popup can both say it: once
		}
	}

	/** On the tick: each waiting log item whose id can now be found goes; after a few ticks one that can't is let go. */
	private void resolveLogItems()
	{
		int tick = client.getTickCount();
		for (String name : pendingLogs.ready(tick))
		{
			Integer id = logItemId(name);
			if (id != null)
			{
				pendingLogs.resolved(name);
				logged.add(name.toLowerCase(java.util.Locale.ROOT));
				addEvent(Events.Event.logItem(name, id, System.currentTimeMillis()));
			}
		}
		for (String name : pendingLogs.expired(tick))
		{
			logged.add(name.toLowerCase(java.util.Locale.ROOT));
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() == ChatMessageType.TRADE && "Accepted trade.".equals(LogItems.clean(event.getMessage()))
			&& readingMoney())
		{
			if (tradeGiven == null)
			{
				snapshotTrade();                              // the line came after the screen's snapshot was cleared
			}
			List<Money.Stack> given = Money.stacks(tradeGiven);           // the partner's name is never read
			List<Money.Stack> received = Money.stacks(tradeReceived == null ? Map.of() : tradeReceived);
			long now = System.currentTimeMillis();
			addMoney(() -> outbox.trade(now, given, received));
			tradeGiven = null;
			tradeReceived = null;
			return;
		}
		if (event.getType() != ChatMessageType.GAMEMESSAGE || !readingNews()
			|| "runelite".equalsIgnoreCase(event.getName()) || "runelite".equalsIgnoreCase(event.getSender()))
		{
			return;                                       // the game's own lines only, never another plugin's echo
		}
		String text = LogItems.clean(event.getMessage());
		String pet = petWatch.message(text, client.getTickCount());
		if (pet != null)
		{
			addEvent(Events.Event.pet(pet, System.currentTimeMillis()));
		}
		logItem(LogItems.name(text));
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.TRADECONFIRM && readingMoney())
		{
			snapshotTrade();
		}
		if (event.getGroupId() == InterfaceID.QUESTSCROLL && readingNews())
		{
			questsDue = true;                             // checked on the next tick
		}
	}

	/** Sends the news waiting, from the tick: once each ten seconds at most, fifty at a time. */
	private void sendEvents()
	{
		String me = player;
		String link = readingNews() ? SendGate.linkToSend(last, lastLink, config.link(), me) : null;
		if (link == null)
		{
			return;
		}
		long now = System.currentTimeMillis();
		Events batch = events;
		String key = profileKey;
		List<Events.Event> due = batch.due(now);
		if (due.isEmpty())
		{
			return;
		}
		sender.send(link, "event", Instant.ofEpochMilli(now), me.replace('\u00A0', ' '),
			RuneScapeProfileType.getCurrent(client).name(), Map.<String, Object>of("events", due), now, state ->
			{
				if (Drops.ends(state))                    // kept, or refused for good: drop that send
				{
					clientThread.invoke(() ->
					{
						batch.kept(due);
						keepEvents(batch, key);
					});
				}
				else if (state == SendState.FAILED)
				{
					batch.failed(System.currentTimeMillis());
				}
				else
				{
					batch.released();                     // held, too fast or stopped: free for the next
				}
			});
	}

	private void keepEvents()
	{
		keepEvents(events, profileKey);
		eventsDirty = false;
		eventsKept = System.currentTimeMillis();
	}

	private void keepEvents(Events e, String key)
	{
		if (key != null)
		{
			configManager.setConfiguration(OsrsGoalsConfig.GROUP, key, "events", e.toJson(gson));
		}
	}

	/** Keeps the waiting drops in the logged-in account's RuneLite settings, so a restart doesn't lose them. */
	private void keepDrops()
	{
		keepDrops(drops, profileKey);
		dropsDirty = false;
		dropsKept = System.currentTimeMillis();
	}

	/** Under the profile captured at login: at the login screen RuneLite may already have let go of the account's. */
	private void keepDrops(Drops d, String key)
	{
		if (key != null)
		{
			configManager.setConfiguration(OsrsGoalsConfig.GROUP, key, "drops", d.toJson(gson));
		}
	}

	/** What became of a send; on OkHttp's thread. */
	private void sent(SendState state, long at)
	{
		if (state == SendState.OK)
		{
			Instant when = Instant.ofEpochMilli(at);
			SwingUtilities.invokeLater(() -> panel.sentAt(when));
		}
		else if (state != SendState.HELD)
		{
			log.debug("OSRS Goals send: {}", state);
		}
	}

	@Override
	protected void shutDown()
	{
		generation.incrementAndGet();
		if (poll != null)
		{
			poll.cancel(false);
			poll = null;
		}
		Call call = inFlight.getAndSet(null);
		if (call != null)
		{
			call.cancel();
		}
		clientToolbar.removeNavigation(button);
		overlayManager.remove(overlay);
		keepDrops();
		keepEvents();
		keepBank();
		keepMoney();
		geWatch.clear();
		geReplay.clear();
		resetNews();
		recentItems.clear();
		pendingLogs.clear();
		logSync.stop();
		clientThread.invoke(this::hideLogButton);
		overlayManager.remove(strip);
		strip.removeMenuEntry(MenuAction.RUNELITE_OVERLAY, "Clear", "focus");
		strip.show(null);
		xp.clear();
		holdings.clear();
		storages.clear();                                 // a plugin turned off and on may come back on another account
		potionsDue = false;
		last = null;
		lastLink = null;
		player = null;
		chat.clear();
	}

	/** The target on a goal in the panel (null: the gold one, to clear); the config change redraws both. */
	/** The open step the player follows on a goal (null: the app's own), kept in their RuneLite settings, never sent. */
	private void follow(String key, String step)
	{
		Map<String, String> m = new HashMap<>(picks);
		if (step == null)
		{
			m.remove(key);
		}
		else
		{
			m.put(key, step);
		}
		configManager.setConfiguration(OsrsGoalsConfig.GROUP, "picks", gson.toJson(m));
	}

	private Map<String, String> readPicks()
	{
		try
		{
			Map<String, String> m = gson.fromJson(config.picks(), new TypeToken<Map<String, String>>()
			{
			}.getType());
			return m == null ? Map.of() : Map.copyOf(m);
		}
		catch (RuntimeException e)
		{
			return Map.of();
		}
	}

	private void focusOn(String key)
	{
		if (key == null)
		{
			configManager.setConfiguration(OsrsGoalsConfig.GROUP, "focus", "none");   // hidden until a target is tapped
		}
		else if (key.isEmpty())
		{
			configManager.unsetConfiguration(OsrsGoalsConfig.GROUP, "focus");        // follow the top of the board
		}
		else
		{
			configManager.setConfiguration(OsrsGoalsConfig.GROUP, "focus", key);
		}
	}

	/** Whether the account logged in is the one the link belongs to: only then do its XP and bank fill the goals (an
	 * alt's never fill the main's). */
	private boolean mine()
	{
		PanelData data = last;
		return data != null && PanelData.sameAccount(player, data.rsn);
	}

	/** The strip for the focus goal from the latest read, with live XP and holdings when they're this account's.
	 * Nothing while Connect is off. */
	private void updateStrip()
	{
		boolean mine = mine();
		PanelData data = last;
		strip.show(config.connect() ? FocusView.of(data, PanelData.focusKey(config.focus(), data), mine ? xp : Map.of(),
			mine ? holdings : null, picks) : null);
	}

	/** Something the counts depend on changed: the strip now, the panel at most once a second. */
	private void changed()
	{
		updateStrip();
		if (panelPending.compareAndSet(false, true))
		{
			executor.schedule(() ->
			{
				panelPending.set(false);
				boolean mine = mine();
				Map<Skill, Integer> live = mine ? Map.copyOf(xp) : Map.of();
				Holdings held = mine ? holdings : null;
				SwingUtilities.invokeLater(() -> panel.refresh(live, held));
			}, 1, TimeUnit.SECONDS);
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int container = event.getContainerId();
		if ((container == InventoryID.TRADEOFFER || container == (InventoryID.TRADEOFFER | 0x8000)) && tradeGiven != null)
		{
			snapshotTrade();                                  // the confirm screen open: keep both sides current
			return;
		}
		if (container != InventoryID.BANK && container != InventoryID.INV && container != InventoryID.SEED_VAULT
			|| event.getItemContainer() == null)
		{
			return;
		}
		Item[] items = event.getItemContainer().getItems();
		int[] ids = new int[items.length];
		int[] qtys = new int[items.length];
		for (int i = 0; i < items.length; i++)
		{
			ids[i] = items[i] == null ? 0 : items[i].getId();
			qtys[i] = items[i] == null ? 0 : items[i].getQuantity();
		}
		Map<Integer, Integer> counts = GearBody.counts(ids, qtys, itemManager::canonicalize);   // noted counts as the item
		if (container == InventoryID.SEED_VAULT)
		{
			if (readingBank())
			{
				storages.saw("seed_vault", GearBody.items(counts));
			}
			return;
		}
		if (container == InventoryID.BANK)
		{
			holdings.setBank(counts);
			bankDirty = true;                             // kept when the bank closes, not on every change
			if (readingBank())
			{
				storages.saw("bank", GearBody.items(counts));
			}
		}
		else
		{
			holdings.setInventory(counts);
		}
		changed();
	}

	/** Whether the bank, storages and gear are read for sending: Connect and "My bank and gear" on, logged in. */
	private boolean readingBank()
	{
		return config.connect() && config.sendBank() && player != null;
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN)
		{
			keepBank();
		}
		if (event.getGroupId() == InterfaceID.COLLECTION)
		{
			logSync.stop();                                   // a read never runs past its own log
		}
		if (event.getGroupId() == InterfaceID.TRADECONFIRM)
		{
			tradeClosing = true;                              // cleared at the next tick: "Accepted trade." can come first
		}
		if ((event.getGroupId() == InterfaceID.KILL_LOG || event.getGroupId() == InterfaceID.JOURNALSCROLL) && readingKills())
		{
			wantKills();                                  // RuneLite read the log's counts and best times as it opened
		}
		if (!readingBank())
		{
			return;
		}
		if (event.getGroupId() == InterfaceID.BANKMAIN)
		{
			storages.wanted("bank");
			storages.wanted("potion_storage");
		}
		else if (event.getGroupId() == InterfaceID.SEED_VAULT || event.getGroupId() == InterfaceID.SEED_VAULT_DEPOSIT)
		{
			storages.wanted("seed_vault");
		}
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		if (event.getScriptId() == ScriptID.BANKMAIN_FINISHBUILDING && readingBank())
		{
			potionsDue = true;                            // read next client tick: no script may run inside a script
		}
		if (event.getScriptId() == LOG_ITEM && logSync.reading() && event.getScriptEvent() != null
			&& client.getVarbitValue(VarbitID.COLLECTION_POH_HOST_BOOK_OPEN) == 0)   // never someone else's log
		{
			Object[] args = event.getScriptEvent().getArguments();
			if (args != null && args.length > 2 && args[1] instanceof Integer && args[2] instanceof Integer)
			{
				logSync.item((Integer) args[1], (Integer) args[2], client.getTickCount());
			}
		}
		if (event.getScriptId() == ScriptID.NOTIFICATION_START)
		{
			logPopup = true;                              // the game's popup, when its chat line is off (as Dink reads it)
		}
		else if (event.getScriptId() == ScriptID.NOTIFICATION_DELAY && logPopup)
		{
			logPopup = false;
			if (readingNews() && "Collection log".equalsIgnoreCase(LogItems.clean(client.getVarcStrValue(VarClientID.NOTIFICATION_TITLE))))
			{
				String name = LogItems.clean(client.getVarcStrValue(VarClientID.NOTIFICATION_MAIN)).replace("New item:", "").trim();
				String pet = petWatch.named(name, client.getTickCount());
				if (pet != null)
				{
					addEvent(Events.Event.pet(pet, System.currentTimeMillis()));
				}
				logItem(name);
			}
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (potionVars != null && potionVars.contains(event.getVarpId()) && readingBank())
		{
			potionsDue = true;
		}
		if (readingNews())
		{
			AccountBody.Diary d = event.getVarbitId() == -1 ? null : diaryWatch.changed(event.getVarbitId(), event.getValue());
			if (d != null)
			{
				addEvent(Events.Event.diary(d.area, d.tier, System.currentTimeMillis()));
			}
			if (event.getVarpId() == VarPlayerID.QP)
			{
				questsDue = true;                         // checked on the next tick
			}
		}
	}

	@Subscribe
	public void onClientTick(ClientTick tick)
	{
		if (!potionsDue)
		{
			return;
		}
		potionsDue = false;
		storages.saw("potion_storage", readPotions());
		Widget store = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
		if (store != null && potionVars == null && store.getVarTransmitTrigger() != null)
		{
			potionVars = new HashSet<>();
			for (int v : store.getVarTransmitTrigger())
			{
				potionVars.add(v);
			}
		}
	}

	/** Potion storage in doses of each potion's 1-dose item, through the game's own dose script (as the Group Ironmen
	 * Tracker reads it). On the client thread. */
	private Map<Integer, Integer> readPotions()
	{
		Map<Integer, Integer> doses = new HashMap<>();
		for (int list : new int[]{EnumID.POTIONSTORE_POTIONS, EnumID.POTIONSTORE_UNFINISHED_POTIONS})
		{
			EnumComposition potions = client.getEnum(list);
			if (potions == null)
			{
				continue;
			}
			for (int potion : potions.getIntVals())
			{
				EnumComposition kinds = client.getEnum(potion);
				if (kinds == null)
				{
					continue;
				}
				client.runScript(ScriptID.POTIONSTORE_DOSES, potion);
				int n = client.getIntStack()[0];
				int oneDose = itemManager.canonicalize(kinds.getIntValue(1));
				if (n > 0 && oneDose > 0)
				{
					doses.merge(oneDose, n, Integer::sum);
				}
			}
		}
		return GearBody.items(doses);
	}

	/** Whether deaths, trades and GE offers are read for sending: Connect and "My deaths, trades and GE offers" on,
	 * logged in. Never another player's name: no killer, no trade partner. */
	private boolean readingMoney()
	{
		return config.connect() && config.sendMoney() && player != null;
	}

	/** What the player holds and wears, by item. */
	private Map<Integer, Integer> held()
	{
		Map<Integer, Integer> out = new HashMap<>();
		for (int container : new int[]{InventoryID.INV, InventoryID.WORN})
		{
			int[][] s = stacks(client.getItemContainer(container));
			GearBody.counts(s[0], s[1], id -> id).forEach((id, qty) -> out.merge(id, qty, Integer::sum));
		}
		return out;
	}

	/** Both sides of the confirmed trade, by item (ours given, theirs received). */
	private void snapshotTrade()
	{
		int[][] mine = stacks(client.getItemContainer(InventoryID.TRADEOFFER));
		int[][] theirs = stacks(client.getItemContainer(InventoryID.TRADEOFFER | 0x8000));
		tradeGiven = GearBody.counts(mine[0], mine[1], id -> id);
		tradeReceived = GearBody.counts(theirs[0], theirs[1], id -> id);
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		if (event.getActor() != client.getLocalPlayer() || !readingMoney())
		{
			return;                                       // only the player's own death; who killed them is never read
		}
		long now = System.currentTimeMillis();
		int region = WorldPoint.fromLocalInstance(client, client.getLocalPlayer().getLocalLocation()).getRegionID();
		if (Money.safe(region))                           // read here only to tell a safe death; never sent
		{
			addMoney(() -> outbox.death(now, List.of()));
			return;
		}
		deathBefore = held();
		deathAt = now;
		deathTick = client.getTickCount();
	}

	@Subscribe
	public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged event)
	{
		if (!config.connect() || !config.sendMoney() || event.getOffer() == null)
		{
			return;
		}
		GrandExchangeOfferState state = event.getOffer().getState();
		if (state == GrandExchangeOfferState.EMPTY && client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		Object[] offer = {event.getSlot(), event.getOffer().getItemId(), event.getOffer().getTotalQuantity(),
			event.getOffer().getPrice(), event.getOffer().getSpent(), event.getOffer().getQuantitySold(), state.name()};
		if (player == null)
		{
			geReplay.add(offer);                              // the login replay, before the account is known: kept
			return;
		}
		geOffer(offer);
	}

	/** An offer change {slot, item, qty, price, spent, filled, state}: queued unless already sent or held. */
	private void geOffer(Object[] o)
	{
		long now = System.currentTimeMillis();
		int slot = (Integer) o[0];
		int item = (Integer) o[1];
		int qty = (Integer) o[2];
		long price = (Long) o[3];
		long spent = (Long) o[4];
		int filled = (Integer) o[5];
		String state = (String) o[6];
		if (geWatch.changed(slot, item, qty, price, spent, filled, state, now))
		{
			addMoney(() -> outbox.ge(now, slot, item, qty, price, spent, filled, state));
		}
	}

	private void addMoney(Runnable add)
	{
		add.run();
		outboxDirty = true;
	}

	/** On the tick: a death's items once the player is back (what left), a trade's screen closed, GE progress whose minute is up,
	 * and the next waiting send. */
	private void moneyTick()
	{
		int tick = client.getTickCount();
		if (deathTick >= 0 && tick - deathTick >= 10)
		{
			Map<Integer, Integer> before = deathBefore;
			long at = deathAt;
			deathTick = -1;
			deathBefore = null;
			if (before != null && readingMoney())
			{
				List<Money.Stack> lost = Money.lost(before, held());
				addMoney(() -> outbox.death(at, lost));
			}
		}
		if (tradeClosing)
		{
			tradeClosing = false;
			tradeGiven = null;
			tradeReceived = null;
		}
		long now = System.currentTimeMillis();
		for (Money.GeWatch.Offer o : readingMoney() ? geWatch.held(now) : List.<Money.GeWatch.Offer>of())
		{
			addMoney(() -> outbox.ge(now, o.slot, o.item, o.qty, o.price, o.spent, o.filled, o.state));
		}
		if (outboxDirty && now - outboxKept >= 60_000)
		{
			keepMoney();
		}
		sendMoney();
	}

	private void sendMoney()
	{
		String me = player;
		String link = readingMoney() ? SendGate.linkToSend(last, lastLink, config.link(), me) : null;
		if (link == null)
		{
			return;
		}
		long now = System.currentTimeMillis();
		Outbox box = outbox;
		String key = profileKey;
		Outbox.Entry e = box.due(now);
		if (e == null)
		{
			return;
		}
		sender.send(link, e.kind(), Instant.ofEpochMilli(now), me.replace('\u00A0', ' '),
			RuneScapeProfileType.getCurrent(client).name(), e.body(), now, state ->
			{
				if (Drops.ends(state))
				{
					clientThread.invoke(() ->
					{
						box.kept(e);
						keepMoney(box, key);
					});
				}
				else if (state == SendState.FAILED)
				{
					box.failed(System.currentTimeMillis());
				}
				else
				{
					box.released();
				}
			});
	}

	/** GE offers already sent, kept per account, so the login replay and a restart send none again. */
	private void loadGeSent()
	{
		String json = profileKey == null ? null : configManager.getConfiguration(OsrsGoalsConfig.GROUP, profileKey, "ge");
		try
		{
			Map<Integer, Money.GeWatch.Offer> was = json == null ? null : gson.fromJson(json,
				new TypeToken<Map<Integer, Money.GeWatch.Offer>>()
				{
				}.getType());
			geWatch.clear();
			geWatch.restore(was);
		}
		catch (RuntimeException e)
		{
			// a bad saved copy: offers already sent may go again, and the app keeps each once
		}
	}

	private void keepMoney()
	{
		keepMoney(outbox, profileKey);
		outboxDirty = false;
		outboxKept = System.currentTimeMillis();
	}

	private void keepMoney(Outbox box, String key)
	{
		if (key != null)
		{
			configManager.setConfiguration(OsrsGoalsConfig.GROUP, key, "money", box.toJson(gson));
			if (key.equals(profileKey))                       // GE's copy is the logged-in account's only
			{
				configManager.setConfiguration(OsrsGoalsConfig.GROUP, key, "ge", gson.toJson(geWatch.sent()));
			}
		}
	}

	/** Whether the collection log is read for sending: Connect and "My collection log" on, logged in. */
	private boolean readingLog()
	{
		return config.connect() && config.sendLog() && player != null;
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() == LOG_SETUP && readingLog())
		{
			clientThread.invokeLater(this::addLogButton);     // after the log is built, and after other plugins' buttons
		}
	}

	/** A small button in the collection log, left of where WikiSync puts its own: pressing it reads the whole log (as
	 * WikiSync's does). Never in someone else's house, and only with this account's own link. */
	private void addLogButton()
	{
		hideLogButton();
		Widget parent = client.getWidget(InterfaceID.Collection.UNIVERSE);
		Widget search = client.getWidget(InterfaceID.Collection.SEARCH_TOGGLE);
		if (!readingLog() || parent == null || search == null || client.getVarbitValue(VarbitID.COLLECTION_POH_HOST_BOOK_OPEN) == 1
			|| SendGate.linkToSend(last, lastLink, config.link(), player) == null)
		{
			return;
		}
		List<int[]> taken = new ArrayList<>();                 // other plugins' buttons there (WikiSync, Temple)
		for (Widget c : parent.getChildren() == null ? new Widget[0] : parent.getChildren())
		{
			if (c != null && !c.isHidden() && !logButton.contains(c) && c.getXPositionMode() == WidgetPositionMode.ABSOLUTE_RIGHT)
			{
				taken.add(new int[]{c.getOriginalX(), c.getOriginalWidth()});
			}
		}
		int w = 60;
		int h = search.getOriginalHeight();
		int x = LogSync.buttonX(taken);
		int y = search.getOriginalY();
		Widget back = parent.createChild(-1, WidgetType.GRAPHIC).setSpriteId(SpriteID.TRADEBACKING);
		Widget edge = parent.createChild(-1, WidgetType.RECTANGLE).setFilled(false).setTextColor(0x0E0E0C);
		Widget text = parent.createChild(-1, WidgetType.TEXT).setText("OSRS Goals").setTextColor(0xD6D6D6)
			.setFontId(FontID.PLAIN_11).setTextShadowed(true).setXTextAlignment(WidgetTextAlignment.CENTER)
			.setYTextAlignment(WidgetTextAlignment.CENTER);
		for (Widget part : new Widget[]{back, edge, text})
		{
			part.setPos(x, y).setSize(w, h).setXPositionMode(WidgetPositionMode.ABSOLUTE_RIGHT)
				.setYPositionMode(search.getYPositionMode());
			part.revalidate();
			logButton.add(part);
		}
		text.setHasListener(true);
		text.setOnMouseOverListener((JavaScriptCallback) ev ->
		{
			back.setSpriteId(SpriteID.TRADEBACKING_DARK);
			text.setTextColor(0xFFFFFF);
		});
		text.setOnMouseLeaveListener((JavaScriptCallback) ev ->
		{
			back.setSpriteId(SpriteID.TRADEBACKING);
			text.setTextColor(0xD6D6D6);
		});
		text.setAction(0, "Send your collection log to OSRS Goals");
		text.setOnOpListener((JavaScriptCallback) ev -> readLog());
		Widget box = client.getWidget(InterfaceID.Collection.INFINITY);  // the log's drag bar stops short of our button
		Widget bar = box == null || box.getChildren() == null || box.getChildren().length == 0 ? null : box.getChildren()[0];
		if (bar != null)
		{
			int room = box.getWidth() - (x + w) - bar.getOriginalX() - 2;
			if (room > 0 && bar.getOriginalWidth() > room)
			{
				bar.setOriginalWidth(room);
				bar.revalidate();
			}
		}
		parent.revalidate();
	}

	private void hideLogButton()
	{
		for (Widget part : logButton)
		{
			part.setHidden(true);                             // only ours: other plugins' buttons stay
		}
		logButton.clear();
	}

	/** The player's click: the log's own Search lists every obtained item (the game's script 4100), then back to the log. */
	private void readLog()
	{
		if (!readingLog())
		{
			return;
		}
		logSync.start(client.getTickCount());
		client.menuAction(-1, InterfaceID.Collection.SEARCH_TOGGLE, MenuAction.CC_OP, 1, -1, "Search", null);
		client.runScript(LOG_REDRAW);
		chat.add("reading your collection log to send it");
	}

	/** Whether kill counts are read for sending: Connect and "My kills, drops and best times" on, logged in. */
	private boolean readingKills()
	{
		return config.connect() && config.sendKills() && player != null;
	}

	/** Kill counts and best times as RuneLite's Chat Commands plugin keeps them for this account (read only), by the
	 * Hiscores' names, wanted sent. On the client thread. */
	private void wantKills()
	{
		if (!readingKills())
		{
			return;
		}
		Map<String, Map<String, Object>> kills = Kills.body(
			key -> configManager.getRSProfileConfiguration("killcount", key, int.class),
			key -> configManager.getRSProfileConfiguration("personalbest", key, double.class));
		if (!kills.isEmpty())                                 // none saved (Chat Commands off): nothing to send
		{
			storages.saw("kills", kills);
			storages.wanted("kills");
		}
	}

	/** Reads worn gear, the inventory, the rune pouch and the quiver, and wants them sent. On the client thread. */
	private void wantGear()
	{
		if (!readingBank())
		{
			return;
		}
		int[][] worn = stacks(client.getItemContainer(InventoryID.WORN));
		int[][] inv = stacks(client.getItemContainer(InventoryID.INV));
		EnumComposition runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
		int[] pouchIds = new int[POUCH_TYPES.length];
		int[] pouchQtys = new int[POUCH_TYPES.length];
		for (int i = 0; i < POUCH_TYPES.length; i++)
		{
			int type = client.getVarbitValue(POUCH_TYPES[i]);
			pouchIds[i] = type > 0 && runes != null ? runes.getIntValue(type) : 0;
			pouchQtys[i] = client.getVarbitValue(POUCH_QTYS[i]);
		}
		int ammo = client.getVarpValue(VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO);
		storages.saw("gear", GearBody.gear(GearBody.worn(worn[0], worn[1]), GearBody.inventory(inv[0], inv[1]),
			GearBody.runePouch(pouchIds, pouchQtys),
			GearBody.quiver(ammo > 0 ? itemManager.canonicalize(ammo) : 0,
				client.getVarpValue(VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO_AMOUNT))));
		storages.wanted("gear");
	}

	/** A container's slots as canonical ids and quantities, empty when the game hasn't shown it. */
	private int[][] stacks(ItemContainer c)
	{
		Item[] items = c == null ? new Item[0] : c.getItems();
		int[] ids = new int[items.length];
		int[] qtys = new int[items.length];
		for (int i = 0; i < items.length; i++)
		{
			ids[i] = items[i] == null || items[i].getId() <= 0 ? 0 : itemManager.canonicalize(items[i].getId());
			qtys[i] = items[i] == null ? 0 : items[i].getQuantity();
		}
		return new int[][]{ids, qtys};
	}

	private static final List<String> STORAGE_KINDS = List.of("bank", "seed_vault", "potion_storage", "kills",
		"collection_log");

	/** Sends whatever of the bank, storages and gear is due (from the tick), or, leaving, every storage that changed
	 * since the app kept it (at logout, so the last bank visit isn't lost). On the client thread. */
	private void sendStorages(boolean leaving)
	{
		String me = player;
		String link = config.connect() && me != null ? SendGate.linkToSend(last, lastLink, config.link(), me) : null;
		if (link == null || !config.sendBank() && !config.sendKills() && !config.sendLog())
		{
			return;
		}
		long now = System.currentTimeMillis();
		String profile = RuneScapeProfileType.getCurrent(client).name();
		Map<String, Object> dueNow = leaving ? storages.leaving(STORAGE_KINDS) : storages.due(now);
		dueNow.keySet().removeIf(kind -> !("kills".equals(kind) ? config.sendKills()
			: "collection_log".equals(kind) ? config.sendLog() : config.sendBank()));      // switched off since
		for (Map.Entry<String, Object> due : dueNow.entrySet())
		{
			String kind = due.getKey();
			Object value = due.getValue();
			@SuppressWarnings("unchecked")
			Map<String, Object> body = "gear".equals(kind) || "kills".equals(kind) ? (Map<String, Object>) value
				: Map.of("items", value);
			sender.send(link, kind, Instant.ofEpochMilli(now), me.replace('\u00A0', ' '), profile, body, now, state ->
			{
				if (Drops.ends(state))                    // kept, or refused for good: drop that send
				{
					storages.kept(kind, value);
				}
			});
		}
	}

	/** Keeps the bank as last seen in this account's settings, for the panel's counts next session; only with Connect on
	 * (without it the panel shows nothing), and only when it changed. */
	private void keepBank()
	{
		if (bankDirty && config.connect() && player != null)
		{
			configManager.setRSProfileConfiguration(OsrsGoalsConfig.GROUP, "bank", gson.toJson(holdings.bank()));
		}
		bankDirty = false;
	}

	/** The bank as last seen on this account, kept in RuneLite between sessions (the game only shows it once opened). */
	private void loadBank()
	{
		String saved = configManager.getRSProfileConfiguration(OsrsGoalsConfig.GROUP, "bank");
		if (saved == null || saved.isEmpty())
		{
			return;
		}
		try
		{
			Map<Integer, Integer> counts = gson.fromJson(saved, new TypeToken<Map<Integer, Integer>>()
			{
			}.getType());
			if (counts != null)
			{
				holdings.setBank(counts);
			}
		}
		catch (RuntimeException e)
		{
			log.debug("OSRS Goals couldn't read the saved bank", e);
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		xp.put(event.getSkill(), event.getXp());
		if (readingNews() && event.getSkill() != Skill.OVERALL)
		{
			Integer level = levelWatch.changed(event.getSkill(), event.getLevel());
			if (level != null)
			{
				addEvent(Events.Event.level(event.getSkill().getName(), Math.min(level, 99), System.currentTimeMillis()));
			}
		}
		changed();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN && player == null)
		{
			ticksSinceLogin = 0;
			loginSent = false;
		}
		if (event.getGameState() == GameState.HOPPING)
		{
			resetNews();                                  // the next world's first values aren't news
		}
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			sendStorages(true);                           // the last bank visit, while the account is still known
			keepBank();
			keepDrops();                                  // before the account goes
			keepEvents();
			keepMoney();
			drops = new Drops();
			events = new Events();
			outbox = new Outbox();
			geWatch.clear();
			geReplay.clear();
			deathTick = -1;
			deathBefore = null;
			tradeGiven = null;
			tradeReceived = null;
			resetNews();
			logged.clear();
			recentItems.clear();
			pendingLogs.clear();
			logSync.stop();
			profileKey = null;
			storages.clear();                             // nothing seen on this account goes under the next
			potionsDue = false;
			xp.clear();                                   // another account may log in next
			holdings.clear();
			player = null;
			SwingUtilities.invokeLater(() -> panel.setLoggedIn(false));
			changed();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!OsrsGoalsConfig.GROUP.equals(event.getGroup()) || event.getProfile() != null)
		{
			return;                                         // not ours, or RuneLite's own per-account write
		}
		if (SendGate.unlinks(event.getProfile(), event.getKey(), event.getNewValue(), player))
		{
			configManager.unsetRSProfileConfiguration(OsrsGoalsConfig.GROUP, "link");   // the player removed this account's link
		}
		if (OsrsGoalsConfig.GROUP.equals(event.getGroup()) && "picks".equals(event.getKey()))
		{
			picks = readPicks();
			Map<String, String> followed = picks;
			SwingUtilities.invokeLater(() -> panel.setPicks(followed));
			updateStrip();
			return;
		}
		if (OsrsGoalsConfig.GROUP.equals(event.getGroup()) && "focus".equals(event.getKey()))
		{
			String focus = config.focus();
			SwingUtilities.invokeLater(() -> panel.setFocus(focus));
			updateStrip();
			return;
		}
		if (OsrsGoalsConfig.GROUP.equals(event.getGroup()) && ("connect".equals(event.getKey()) || "sendLog".equals(event.getKey())))
		{
			clientThread.invoke(() ->
			{
				if (!readingLog())
				{
					hideLogButton();                              // switched off with the log open
				}
			});
		}
		if (OsrsGoalsConfig.GROUP.equals(event.getGroup()) && "link".equals(event.getKey()))
		{
			storages.newLink();                               // a new link gets the bank, storages, gear and log once
		}
		if (OsrsGoalsConfig.GROUP.equals(event.getGroup()) && ("link".equals(event.getKey()) || "connect".equals(event.getKey())))
		{
			generation.incrementAndGet();
			celebrations.reset();
			executor.execute(this::refresh);
		}
	}

	private void refresh()
	{
		int asked = generation.get();                                      // before the settings it reads, so a change
		if (!config.connect())                                             // made while reading them drops this read
		{
			last = null;
			lastLink = null;
			updateStrip();
			panel.showMessage(OFF);
			return;
		}
		String typed = config.link();
		String link = PanelData.link(typed);
		if (link == null)
		{
			last = null;
			lastLink = null;
			updateStrip();
			panel.showMessage(typed == null || typed.trim().isEmpty() ? NO_LINK : BAD_LINK);
			return;
		}
		Request request = new Request.Builder().url(link).header("Accept", "application/json").build();
		Call call = direct.newCall(request);
		inFlight.set(call);
		call.enqueue(new Callback()
		{
			@Override
			public void onFailure(Call c, IOException e)
			{
				log.debug("OSRS Goals unreachable", e);
				if (asked == generation.get())
				{
					panel.showMessage(OFFLINE);
				}
			}

			@Override
			public void onResponse(Call c, Response response)
			{
				try (ResponseBody body = response.body())
				{
					if (asked != generation.get())
					{
						return;                                   // stopped, or a new link, since this was asked
					}
					if (response.code() == 404)
					{
						last = null;
						lastLink = null;
						updateStrip();
						panel.showMessage(GONE);
						return;
					}
					if (!response.isSuccessful() || body == null)
					{
						panel.showMessage(OFFLINE);
						return;
					}
					PanelData data = gson.fromJson(response.peekBody(MOST_BYTES).string(), PanelData.class);
					if (data == null)
					{
						panel.showMessage(OFFLINE);
						return;
					}
					// The check and the read under the lock reset() takes: a read from before a stop or a new link
					// either lands before the reset (which then clears it) or sees the new generation and drops.
					synchronized (celebrations)
					{
						if (asked != generation.get())
						{
							return;
						}
						announce(celebrations.seen(data, config.fireworks(), System.currentTimeMillis()));
					}
					last = data;
					lastLink = link;
					String me = player;
					if (Links.adopt(link, data.rsn, me)
						&& !link.equals(configManager.getRSProfileConfiguration(OsrsGoalsConfig.GROUP, "link")))
					{
						configManager.setRSProfileConfiguration(OsrsGoalsConfig.GROUP, "link", link);   // keep it as this account's
					}
					updateStrip();
					boolean mine = mine();
					panel.show(data, mine ? Map.copyOf(xp) : Map.of(), mine ? holdings : null);
				}
				catch (IOException | RuntimeException | StackOverflowError e)   // a hostile reply never freezes the panel
				{
					log.debug("OSRS Goals sent something unexpected", e);
					panel.showMessage(OFFLINE);
				}
			}
		});
	}

	/** Friends' news waits for the next burst, and goes in the game chat when Chat line is on; none while Fireworks is
	 * Off. True when something now waits. (The test RuneLite, under src/test, also calls this to show a burst.) */
	boolean announce(List<String> news)
	{
		List<String> set = celebrations.queue(news, config.fireworks(), System.currentTimeMillis());
		if (config.chatLine())
		{
			chat.addAll(set);
		}
		return !set.isEmpty();
	}

	/** How long until the next burst may show, in milliseconds (for the test RuneLite's ::fireworks). */
	long nextBurstIn()
	{
		return celebrations.nextBurstIn(System.currentTimeMillis());
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (player == null && client.getLocalPlayer() != null && client.getLocalPlayer().getName() != null)
		{
			player = client.getLocalPlayer().getName();
			SwingUtilities.invokeLater(() -> panel.setLoggedIn(true));
			loadBank();                                   // the account's profile is set by now
			profileKey = configManager.getRSProfileKey();
			drops = Drops.fromJson(gson, profileKey == null ? null
				: configManager.getConfiguration(OsrsGoalsConfig.GROUP, profileKey, "drops"));
			events = Events.fromJson(gson, profileKey == null ? null
				: configManager.getConfiguration(OsrsGoalsConfig.GROUP, profileKey, "events"));
			outbox = Outbox.fromJson(gson, profileKey == null ? null
				: configManager.getConfiguration(OsrsGoalsConfig.GROUP, profileKey, "money"));
			loadGeSent();
			for (Object[] o : new ArrayList<>(geReplay))
			{
				geOffer(o);                                   // offers finished while logged out go now
			}
			geReplay.clear();
			String own = configManager.getRSProfileConfiguration(OsrsGoalsConfig.GROUP, "link");
			if (own != null && !own.trim().isEmpty() && !own.equals(config.link()))
			{
				configManager.setConfiguration(OsrsGoalsConfig.GROUP, "link", own);   // this account's own link
			}
			changed();
		}
		ticksSinceLogin++;
		if (player != null)
		{
			warmTicks++;
		}
		if (!warmed && warmTicks >= WARM_UP && readingNews())
		{
			warmNews();
		}
		if (readingNews())
		{
			resolveLogItems();
		}
		moneyTick();
		Map<Integer, Integer> logItems = logSync.due(client.getTickCount());
		if (logItems != null && !logItems.isEmpty() && readingLog())
		{
			storages.saw("collection_log", logItems);
			storages.wanted("collection_log");
			chat.add("read your collection log: " + logItems.size() + " items");
		}
		if (questsDue && warmed && readingNews())
		{
			questsDue = false;
			for (String quest : questWatch.finished(questStates()))
			{
				addEvent(Events.Event.quest(quest, System.currentTimeMillis()));
			}
		}
		if (dropsDirty && System.currentTimeMillis() - dropsKept >= 60_000)
		{
			keepDrops();                                  // at most once a minute, so a crash loses a minute at worst
		}
		if (eventsDirty && System.currentTimeMillis() - eventsKept >= 60_000)
		{
			keepEvents();
		}
		sendEvents();
		if (!loginSent && ticksSinceLogin >= 10 && player != null && mine())
		{
			loginSent = true;
			lastCadence = System.currentTimeMillis();
			sendAccount();
			wantGear();
			wantKills();
		}
		else if (loginSent && SendGate.hourly(System.currentTimeMillis(), lastCadence))
		{
			lastCadence = System.currentTimeMillis();     // whether or not anything goes: never every tick
			sendAccount();
			wantGear();
			wantKills();
		}
		sendStorages(false);
		for (String line = chat.poll(); line != null; line = chat.poll())
		{
			String message = new ChatMessageBuilder()
				.append(ChatColorType.HIGHLIGHT).append("OSRS Goals: ")
				.append(ChatColorType.NORMAL).append(line)
				.build();
			chatMessageManager.queue(QueuedMessage.builder().type(ChatMessageType.CONSOLE).runeLiteFormattedMessage(message).build());
		}
		long now = System.currentTimeMillis();
		String burst = celebrations.due(config.fireworks(), now, busy());
		if (burst != null)
		{
			log.debug("OSRS Goals burst shown");                       // never its words: friends' names stay out of logs
			overlay.show(burst, now);
		}
	}

	/** In combat, a raid, an instance or the Wilderness: fireworks wait. */
	private boolean busy()
	{
		WorldView view = client.getTopLevelWorldView();
		if (view == null || view.isInstance() || client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1
			|| client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON) == 1)
		{
			return true;
		}
		Player me = client.getLocalPlayer();
		if (me == null || me.getHealthRatio() != -1)                   // a health bar over you: something is hitting you
		{
			return true;
		}
		Actor target = me.getInteracting();
		return target instanceof Player || target instanceof NPC && ((NPC) target).getCombatLevel() > 0;
	}

	@Provides
	OsrsGoalsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(OsrsGoalsConfig.class);
	}
}

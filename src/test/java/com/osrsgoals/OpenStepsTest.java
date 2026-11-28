package com.osrsgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import com.google.gson.Gson;
import java.util.Map;
import org.junit.Test;

public class OpenStepsTest
{
	static final String QP = "{\"kind\":\"qp\",\"step\":\"175 Quest Points\",\"detail\":\"120 / 175 QP\","
		+ "\"bar\":{\"value\":120,\"max\":175,\"text\":\"120 / 175\",\"fill\":0.686}}";
	static final String GOLEM = "{\"kind\":\"quest\",\"step\":\"The Golem\",\"detail\":\"Not started\",\"bar\":null,"
		+ "\"materials\":[{\"id\":229,\"name\":\"Vial\",\"qty\":1},{\"id\":970,\"name\":\"Papyrus\",\"qty\":1}]}";
	/** Barrows Gloves with three steps open: its own (70 Cooking), 175 Quest Points and The Golem. */
	static final String BARROWS_OPEN = FocusViewTest.COOKING_USES.substring(0, FocusViewTest.COOKING_USES.length() - 1)
		+ ",\"open\":[" + FocusViewTest.COOKING_USES + "," + QP + "," + GOLEM + "]}";

	static PanelData.Step barrows()
	{
		return new Gson().fromJson(BARROWS_OPEN, PanelData.Step.class);
	}

	@Test
	public void openStepsAreRead()
	{
		PanelData.Step s = barrows();
		assertEquals(3, s.open.size());
		assertEquals("The Golem", s.open.get(2).step);
		assertEquals(2, s.open.get(2).materials.size());
	}

	@Test
	public void theShownStepFollowsThePickAndKeepsTheGoal()
	{
		PanelData.Step shown = PanelData.shown(barrows(), "The Golem");
		assertEquals("The Golem", shown.step);
		assertEquals("quest", shown.kind);
		assertEquals("Barrows Gloves", shown.goal);
		assertEquals("id:g12", shown.key());
		assertEquals(3, shown.open.size());                                   // the arrows still go round
		assertEquals(2, PanelData.index(barrows(), "The Golem"));
	}

	@Test
	public void aPickNoLongerOpenFallsBackToTheCurrentStep()
	{
		PanelData.Step s = barrows();
		assertSame(s, PanelData.shown(s, "Fishing Contest"));
		assertSame(s, PanelData.shown(s, null));
		assertEquals(0, PanelData.index(s, "Fishing Contest"));
	}

	@Test
	public void noOpenListIsTheStepItself()
	{
		PanelData.Step s = new Gson().fromJson(FocusViewTest.COOKING, PanelData.Step.class);
		assertSame(s, PanelData.shown(s, "The Golem"));
	}

	@Test
	public void theStripFollowsThePick()
	{
		FocusView v = FocusView.of(FocusViewTest.reply(BARROWS_OPEN), "id:g12", Map.of(), new Holdings(),
			Map.of("id:g12", "The Golem"));
		assertEquals("The Golem", v.step);
		assertEquals("Barrows Gloves", v.goal);
	}

	@Test
	public void aPickedLevelStepKeepsItsStages()
	{
		String hunter = FocusViewTest.HUNTER;
		String item = FocusViewTest.COOKING_USES.substring(0, FocusViewTest.COOKING_USES.length() - 1)
			+ ",\"open\":[" + FocusViewTest.COOKING_USES + "," + hunter + "]}";
		PanelData.Step shown = PanelData.shown(new Gson().fromJson(item, PanelData.Step.class), "50 Hunter");
		assertEquals(3, shown.methods.size());
	}
}

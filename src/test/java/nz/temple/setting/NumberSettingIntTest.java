package nz.temple.setting;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NumberSettingIntTest {
	@Test
	void getIntRoundsLikeTheCastsItReplaces() {
		NumberSetting ticks = new NumberSetting("Delay", 3, 0, 20, 0.1, " t");
		assertEquals(3, ticks.getInt());
		ticks.set(2.5);
		assertEquals(3, ticks.getInt());
		ticks.set(2.4);
		assertEquals(2, ticks.getInt());
		NumberSetting percent = new NumberSetting("Charge", 90, 0, 100, 1, "%");
		assertEquals(90, percent.getInt());
	}
}

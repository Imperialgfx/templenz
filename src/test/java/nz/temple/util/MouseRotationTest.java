package nz.temple.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MouseRotationTest {
	@Test
	void completeTurnStaysInsideTheCapAcrossSensitivities() {
		for (double sensitivity : new double[] {0, 0.25, 0.5, 1}) {
			var look = MouseRotation.toward(20, -10, 170, 80, 15, sensitivity);
			assertTrue(Math.hypot(look.yaw() - 20, look.pitch() + 10) <= 15.0001);
		}
	}

	@Test
	void aTurnUsesWholeMouseCountsOnBothAxes() {
		double unit = MouseRotation.unit(0.5);
		var look = MouseRotation.toward(0, 0, 47.3f, -21.9f, 60, 0.5);
		assertEquals(Math.rint(look.yaw() / unit), look.yaw() / unit, 0.0001);
		assertEquals(Math.rint(look.pitch() / unit), look.pitch() / unit, 0.0001);
	}

	@Test
	void yawCrossesTheSeamContinuouslyWithoutAFullTurn() {
		var look = MouseRotation.toward(179, 0, -179, 0, 10, 0.5);
		assertTrue(look.yaw() > 179 && look.yaw() <= 181);
	}

	@Test
	void pitchRemainsLegalAndAZeroBudgetDoesNotTurn() {
		var clamped = MouseRotation.toward(0, 89, 0, 120, 60, 0.5);
		assertTrue(clamped.pitch() <= 90 && clamped.pitch() >= 89);
		assertEquals(new MouseRotation.Look(20, 30), MouseRotation.toward(20, 30, 90, -90, 0, 0.5));
	}

	@Test
	void invalidInputCannotCreateAnInvalidLookPacket() {
		assertThrows(IllegalArgumentException.class, () -> MouseRotation.toward(0, 0, Float.NaN, 0, 20, 0.5));
		assertThrows(IllegalArgumentException.class, () -> MouseRotation.toward(0, 0, 20, 0, 20, Double.NaN));
	}
}

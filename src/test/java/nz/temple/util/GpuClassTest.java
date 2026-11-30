package nz.temple.util;

import org.junit.jupiter.api.Test;

import static nz.temple.util.QualityGovernor.HIGH;
import static nz.temple.util.QualityGovernor.LOW;
import static nz.temple.util.QualityGovernor.MEDIUM;
import static nz.temple.util.QualityGovernor.POTATO;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GpuClassTest {
	private static int card(String name, String kind) {
		return GpuClass.classify(name, kind, 8, 4096);
	}

	@Test
	void softwareAndOldIntegratedAreTheCheapestLevel() {
		assertEquals(POTATO, card("llvmpipe (LLVM 15.0.7, 256 bits)", null));
		assertEquals(POTATO, card("Microsoft Basic Render Driver", "CPU"));
		assertEquals(POTATO, card("Intel(R) UHD Graphics 620", "INTEGRATED"));
		assertEquals(POTATO, card("Intel(R) HD Graphics 4000", null));
		assertEquals(POTATO, card("AMD Radeon R5 Graphics", "INTEGRATED"));
		assertEquals(POTATO, card("NVIDIA GeForce GT 710/PCIe/SSE2", "DISCRETE"));
	}

	@Test
	void modernIntegratedAndEntryCardsAreLow() {
		assertEquals(LOW, card("Intel(R) Iris(R) Xe Graphics", "INTEGRATED"));
		assertEquals(LOW, card("AMD Radeon(TM) Graphics", "INTEGRATED"));
		assertEquals(LOW, card("AMD Radeon(TM) Vega 8 Graphics", null));
		assertEquals(LOW, card("NVIDIA GeForce MX450", "DISCRETE"));
		assertEquals(LOW, card("NVIDIA GeForce GT 1030", "DISCRETE"));
	}

	@Test
	void midRangeIsMedium() {
		assertEquals(MEDIUM, card("NVIDIA GeForce GTX 1050 Ti/PCIe/SSE2", "DISCRETE"));
		assertEquals(MEDIUM, card("AMD Radeon 780M Graphics", "INTEGRATED"));
		assertEquals(MEDIUM, card("Radeon RX 580 Series", "DISCRETE"));
		assertEquals(MEDIUM, card("Intel(R) Arc(TM) Graphics", "INTEGRATED"));
		assertEquals(MEDIUM, card("Apple M1", null));
	}

	@Test
	void gamingCardsAreHigh() {
		assertEquals(HIGH, card("NVIDIA GeForce RTX 3070/PCIe/SSE2", "DISCRETE"));
		assertEquals(HIGH, card("AMD Radeon RX 7800 XT", "DISCRETE"));
		assertEquals(HIGH, card("Intel(R) Arc(TM) A770 Graphics", "DISCRETE"));
		assertEquals(HIGH, card("Some future card", "DISCRETE"));
	}

	@Test
	void weakCpuOrSmallHeapCapsTheGuess() {
		assertEquals(LOW, GpuClass.classify("NVIDIA GeForce RTX 3070", "DISCRETE", 2, 4096));
		assertEquals(LOW, GpuClass.classify("NVIDIA GeForce RTX 3070", "DISCRETE", 8, 1024));
	}

	@Test
	void weakCardsThatUsedToPassForGamingCards() {
		assertEquals(POTATO, card("AMD Radeon(TM) R7 Graphics", null));
		assertEquals(POTATO, card("AMD Radeon (TM) R7 M360", null));
		assertEquals(POTATO, card("NVIDIA GeForce GT 730M/PCIe/SSE2", "DISCRETE"));
		assertEquals(POTATO, card("NVIDIA GeForce 920M/PCIe/SSE2", "DISCRETE"));
		assertEquals(POTATO, card("NVIDIA GeForce GTX 660M/PCIe/SSE2", "DISCRETE"));
		assertEquals(POTATO, card("Quadro P400/PCIe/SSE2", "DISCRETE"));
		assertEquals(LOW, card("AMD Radeon(TM) Vega 10 Graphics", null));
		assertEquals(LOW, card("AMD Radeon(TM) RX Vega 11 Graphics", null));
		assertEquals(LOW, card("NVIDIA GeForce 940MX/PCIe/SSE2", "DISCRETE"));
		assertEquals(LOW, card("NVIDIA GeForce GTX 1630/PCIe/SSE2", "DISCRETE"));
		assertEquals(LOW, card("NVIDIA GeForce GTX 680M/PCIe/SSE2", "DISCRETE"));
		assertEquals(LOW, card("NVIDIA GeForce GTX 960M/PCIe/SSE2", "DISCRETE"));
		assertEquals(LOW, card("NVIDIA GeForce GTX 675MX/PCIe/SSE2", "DISCRETE"));
		assertEquals(LOW, card("Quadro K620/PCIe/SSE2", "DISCRETE"));
		assertEquals(LOW, card("NVIDIA T400 4GB/PCIe/SSE2", "DISCRETE"));
		assertEquals(MEDIUM, card("NVIDIA GeForce GTX 970M/PCIe/SSE2", "DISCRETE"));
		assertEquals(MEDIUM, card("Quadro P1000/PCIe/SSE2", "DISCRETE"));
		assertEquals(LOW, card("AMD Radeon RX 550 Series", "DISCRETE"));
		assertEquals(LOW, card("Radeon RX 550X", "DISCRETE"));
		assertEquals(MEDIUM, card("Radeon RX 560 Series", "DISCRETE"));
		assertEquals(MEDIUM, card("AMD Radeon 680M", null));
	}

	@Test
	void linuxMesaNames() {
		assertEquals(POTATO, card("Mesa Intel(R) UHD Graphics 620 (KBL GT2)", null));
		assertEquals(POTATO, card("Mesa Intel(R) UHD Graphics 770 (ADL-S GT1)", null));
		assertEquals(LOW, card("Mesa Intel(R) Xe Graphics (TGL GT2)", null));
		assertEquals(LOW, card("Mesa Intel(R) Graphics (ADL GT2)", null));
		assertEquals(LOW, card("AMD Radeon Graphics (radeonsi, renoir, LLVM 15.0.7, DRM 3.54, 6.5.0)", null));
		assertEquals(LOW, card("AMD Radeon Vega 8 Graphics (raven, LLVM 15.0.7, DRM 3.49, 6.1.0)", null));
		assertEquals(LOW, card("AMD RAVEN (DRM 3.27.0, 4.19.0, LLVM 7.0.1)", null));
		assertEquals(POTATO, card("AMD KAVERI (DRM 2.50.0, 5.4.0, LLVM 12.0.0)", null));
		assertEquals(MEDIUM, card("AMD Radeon Graphics (radeonsi, rembrandt, LLVM 15.0.7, DRM 3.54, 6.5.0)", null));
		assertEquals(POTATO, card("NV137", null));
		assertEquals(POTATO, card("Gallium 0.4 on NVE7", null));
	}

	@Test
	void namesThatMustNotBeMistakenForWeakerOnes() {
		assertEquals(MEDIUM, card("AMD Radeon RX Vega (vega10, LLVM 15.0.7, DRM 3.49, 6.1.0)", "DISCRETE"));
		assertEquals(MEDIUM, card("AMD Radeon RX Vega (vega10, LLVM 15.0.7, DRM 3.49, 6.1.0)", null));
		assertEquals(MEDIUM, card("Radeon RX Vega 56", "DISCRETE"));
		assertEquals(HIGH, card("AMD Radeon RX 6600M", "DISCRETE"));
		assertEquals(MEDIUM, card("NVIDIA GeForce GTX 1050 Ti/PCIe/SSE2", null));
		assertEquals(HIGH, card("NVIDIA GeForce RTX 4060 Laptop GPU/PCIe/SSE2", "DISCRETE"));
		assertEquals(HIGH, card("NVIDIA GeForce RTX 3070/PCIe/SSE2", null));
	}
}

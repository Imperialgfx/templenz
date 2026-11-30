package nz.temple.event;

public final class PacketReceiveEvent<P> extends Cancellable {
	private final P packet;

	public PacketReceiveEvent(P packet) {
		this.packet = packet;
	}

	public P packet() {
		return packet;
	}
}

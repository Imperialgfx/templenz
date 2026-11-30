package nz.temple.event;

public final class PacketSendEvent<P> extends Cancellable {
	private final P packet;

	public PacketSendEvent(P packet) {
		this.packet = packet;
	}

	public P packet() {
		return packet;
	}
}

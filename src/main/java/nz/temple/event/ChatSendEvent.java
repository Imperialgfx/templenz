package nz.temple.event;

public final class ChatSendEvent extends Cancellable {
	private final String message;
	private final boolean command;

	public ChatSendEvent(String message, boolean command) {
		this.message = message;
		this.command = command;
	}

	public String message() {
		return message;
	}

	public boolean isCommand() {
		return command;
	}

	public String line() {
		return command ? "/" + message : message;
	}
}

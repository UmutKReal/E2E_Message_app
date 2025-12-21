# E2E Messaging App

This project is a secure messaging application with End-to-End encryption using RSA.
It creates a local SQLite database (`chat.db`) to store user keys and offline messages.

## Prerequisites
- Java Development Kit (JDK) installed.
- `sqlite-jdbc` driver (included in `lib/`).

## How to Run

1. **Make scripts executable** (if not already):
   ```bash
   chmod +x run_server.sh run_client.sh
   ```

2. **Start the Server**:
   Open a terminal and run:
   ```bash
   ./run_server.sh
   ```
   The server will start on port 12345.

3. **Start a Client**:
   Open a **new** terminal window and run:
   ```bash
   ./run_client.sh
   ```
   Enter a username when prompted. You can open multiple client terminals to chat between users.

## Project Structure
- `app/src`: Source code (Server, Client, DatabaseManager, RSA).
- `lib`: External libraries (SQLite JDBC driver).
- `chat.db`: SQLite database file (created automatically on first run).

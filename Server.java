import java.io.*;
import java.net.*;
import java.util.*;
import java.sql.*; // Thêm thư viện SQL

public class Server {
    // Lưu danh sách client kèm tên user để quản lý
    private static Map<ClientHandler, String> clients = new HashMap<>();

    public static void main(String[] args) {
        int port = 1234;
        System.out.println("Server đang chạy ở cổng " + port);
        
        // Kiểm tra kết nối DB trước khi chạy
        if (DatabaseHelper.getConnection() == null) {
            System.out.println("LỖI: Không thể kết nối CSDL! Hãy kiểm tra lại XAMPP/MySQL.");
            return;
        }

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            while (true) {
                Socket socket = serverSocket.accept();
                System.out.println("Client mới kết nối từ: " + socket.getInetAddress());

                ClientHandler handler = new ClientHandler(socket);
                handler.start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Gửi tin nhắn cho tất cả (Broadcast)
    static synchronized void broadcast(String message, ClientHandler sender) {
        for (ClientHandler client : clients.keySet()) {
            // Tùy chọn: Có gửi lại cho người gửi không? (Thường là không cần nếu UI client tự hiện)
             client.sendMessage(message);
        }
    }

    // Gửi tin nhắn riêng (Private Message) - Mở rộng sau này
    static synchronized void sendPrivate(String msg, String toUsername) {
        // Logic tìm user và gửi riêng
    }

    static synchronized void addClient(ClientHandler client, String username) {
        clients.put(client, username);
        // Thông báo cho mọi người có người mới vào
        broadcast("SERVER: User [" + username + "] đã tham gia đoạn chat.", null);
    }

    static synchronized void removeClient(ClientHandler client) {
        String username = clients.get(client);
        if (username != null) {
            clients.remove(client);
            broadcast("SERVER: User [" + username + "] đã thoát.", null);
        }
    }
}

// --- CLASS XỬ LÝ KẾT NỐI CLIENT ---
class ClientHandler extends Thread {
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private String username; // Lưu tên người dùng của thread này

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    public void sendMessage(String msg) {
        out.println(msg);
    }

    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            String inputLine;
            while ((inputLine = in.readLine()) != null) {
                // Giao thức giao tiếp: CHỨC_NĂNG:DỮ_LIỆU
                // Ví dụ: "LOGIN:admin:123" hoặc "CHAT:Hello world"
                
                System.out.println("Nhận lệnh: " + inputLine);
                String[] parts = inputLine.split(":", 3); // Tách tối đa 3 phần
                String command = parts[0];

                if (command.equals("LOGIN")) {
                    // Cấu trúc: LOGIN:username:password
                    handleLogin(parts);
                } else if (command.equals("REGISTER")) {
                    // Cấu trúc: REGISTER:username:password
                    handleRegister(parts);
                } else if (command.equals("CHAT")) {
                    // Cấu trúc: CHAT:nội_dung_tin_nhắn
                    if (this.username != null) { // Phải đăng nhập mới được chat
                        String content = parts[1];
                        String fullMsg = this.username + ": " + content;
                        
                        // 1. Lưu vào Database (Yêu cầu đề bài)
                        DatabaseHelper.saveMessage(this.username, content);
                        
                        // 2. Gửi cho mọi người
                        Server.broadcast(fullMsg, this);
                    } else {
                        sendMessage("SYSTEM: Bạn chưa đăng nhập!");
                    }
                }
            }
        } catch (IOException e) {
            System.out.println("Client ngắt kết nối bất ngờ.");
        } finally {
            Server.removeClient(this);
            try { socket.close(); } catch (IOException e) {}
        }
    }

    // Xử lý đăng nhập
    private void handleLogin(String[] parts) {
        if (parts.length < 3) return;
        String user = parts[1];
        String pass = parts[2];

        boolean isValid = DatabaseHelper.checkLogin(user, pass);
        if (isValid) {
            this.username = user;
            sendMessage("LOGIN_SUCCESS");
            Server.addClient(this, user);
        } else {
            sendMessage("LOGIN_FAIL");
        }
    }

    // Xử lý đăng ký
    private void handleRegister(String[] parts) {
        if (parts.length < 3) return;
        String user = parts[1];
        String pass = parts[2];

        boolean isCreated = DatabaseHelper.registerUser(user, pass);
        if (isCreated) {
            sendMessage("REGISTER_SUCCESS");
        } else {
            sendMessage("REGISTER_FAIL"); // Có thể do trùng tên
        }
    }
}

// --- CLASS XỬ LÝ DATABASE (JDBC) ---
class DatabaseHelper {
    // Cấu hình Database - SỬA LẠI CHO ĐÚNG MÁY CỦA BẠN
    private static final String URL = "jdbc:mysql://localhost:3306/ChatAppDB"; 
    private static final String USER = "root";      // Mặc định XAMPP là root
    private static final String PASS = "";          // Mặc định XAMPP không có pass

    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(URL, USER, PASS);
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    // 1. Kiểm tra đăng nhập (Tìm kiếm)
    public static boolean checkLogin(String username, String password) {
        String query = "SELECT * FROM users WHERE username = ? AND password = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setString(1, username);
            stmt.setString(2, password);
            ResultSet rs = stmt.executeQuery();
            return rs.next(); // Nếu có dòng dữ liệu trả về -> Đúng
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // 2. Đăng ký tài khoản (Thêm mới)
    public static boolean registerUser(String username, String password) {
        String query = "INSERT INTO users (username, password) VALUES (?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setString(1, username);
            stmt.setString(2, password);
            int rows = stmt.executeUpdate();
            return rows > 0;
        } catch (SQLException e) {
            // Lỗi thường gặp: Trùng username (Duplicate entry)
            System.out.println("Lỗi đăng ký: " + e.getMessage());
            return false;
        }
    }

    // 3. Lưu tin nhắn (Thêm mới)
    public static void saveMessage(String sender, String content) {
        String query = "INSERT INTO messages (sender_id, content) VALUES ((SELECT id FROM users WHERE username = ?), ?)";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setString(1, sender);
            stmt.setString(2, content);
            stmt.executeUpdate();
            System.out.println("Đã lưu tin nhắn vào DB.");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
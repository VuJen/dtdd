import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;

public class Client {
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    
    // Các thành phần giao diện
    private JFrame loginFrame, chatFrame;
    private JTextField txtUser, txtHost, txtChatInput;
    private JPasswordField txtPass;
    private JTextArea chatArea;
    private String currentUsername;

    public static void main(String[] args) {
        // Làm đẹp giao diện theo hệ điều hành
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception e) {}
        
        new Client().showLogin();
    }

    // --- MÀN HÌNH ĐĂNG NHẬP ---
    public void showLogin() {
        loginFrame = new JFrame("Đăng nhập hệ thống Chat");
        loginFrame.setSize(350, 250);
        loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        loginFrame.setLocationRelativeTo(null); // Căn giữa màn hình
        loginFrame.setLayout(new GridLayout(5, 2, 10, 10));

        loginFrame.add(new JLabel(" Host:"));
        txtHost = new JTextField("localhost");
        loginFrame.add(txtHost);

        loginFrame.add(new JLabel(" Tên đăng nhập:"));
        txtUser = new JTextField();
        loginFrame.add(txtUser);

        loginFrame.add(new JLabel(" Mật khẩu:"));
        txtPass = new JPasswordField();
        loginFrame.add(txtPass);

        JButton btnRegister = new JButton("Đăng ký");
        JButton btnLogin = new JButton("Đăng nhập");
        loginFrame.add(btnRegister);
        loginFrame.add(btnLogin);

        // Sự kiện Đăng nhập
        btnLogin.addActionListener(e -> connectToServer("LOGIN"));
        // Sự kiện Đăng ký
        btnRegister.addActionListener(e -> connectToServer("REGISTER"));

        loginFrame.setVisible(true);
    }

    // Kết nối và xử lý logic Đăng nhập/Đăng ký
    private void connectToServer(String type) {
        String host = txtHost.getText();
        String user = txtUser.getText();
        String pass = new String(txtPass.getPassword());

        if(user.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(loginFrame, "Vui lòng nhập đủ user/pass");
            return;
        }

        try {
            if (socket == null || socket.isClosed()) {
                socket = new Socket(host, 1234);
                out = new PrintWriter(socket.getOutputStream(), true);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            }

            // Gửi lệnh lên Server (Vd: LOGIN:admin:123)
            out.println(type + ":" + user + ":" + pass);

            String response = in.readLine();
            if ("LOGIN_SUCCESS".equals(response)) {
                currentUsername = user;
                loginFrame.dispose(); // Đóng form đăng nhập
                showChatWindow();     // Mở form chat
                startListening();     // Bắt đầu nghe tin nhắn
            } else if ("REGISTER_SUCCESS".equals(response)) {
                JOptionPane.showMessageDialog(loginFrame, "Đăng ký thành công! Hãy đăng nhập.");
            } else {
                JOptionPane.showMessageDialog(loginFrame, "Thất bại: " + response);
            }

        } catch (IOException e) {
            JOptionPane.showMessageDialog(loginFrame, "Lỗi kết nối Server!");
        }
    }

    // --- MÀN HÌNH CHAT CHÍNH ---
    public void showChatWindow() {
        chatFrame = new JFrame("Ứng dụng Chat - User: " + currentUsername);
        chatFrame.setSize(500, 450);
        chatFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        chatFrame.setLayout(new BorderLayout());

        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setFont(new Font("Arial", Font.PLAIN, 14));
        chatFrame.add(new JScrollPane(chatArea), BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        txtChatInput = new JTextField();
        JButton btnSend = new JButton("Gửi");
        
        bottomPanel.add(txtChatInput, BorderLayout.CENTER);
        bottomPanel.add(btnSend, BorderLayout.EAST);
        chatFrame.add(bottomPanel, BorderLayout.SOUTH);

        // Xử lý gửi tin nhắn
        ActionListener sendAction = e -> {
            String msg = txtChatInput.getText();
            if (!msg.isEmpty()) {
                out.println("CHAT:" + msg); // Gửi theo giao thức
                txtChatInput.setText("");
            }
        };
        btnSend.addActionListener(sendAction);
        txtChatInput.addActionListener(sendAction);

        chatFrame.setVisible(true);
    }

    // Luồng nhận tin nhắn từ Server
    private void startListening() {
        new Thread(() -> {
            try {
                String msg;
                while ((msg = in.readLine()) != null) {
                    chatArea.append(msg + "\n");
                    // Tự động cuộn xuống cuối
                    chatArea.setCaretPosition(chatArea.getDocument().getLength());
                }
            } catch (IOException e) {
                chatArea.append("Mất kết nối tới Server...\n");
            }
        }).start();
    }
}
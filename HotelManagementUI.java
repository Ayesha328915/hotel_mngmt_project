import javax.swing.*;
import java.awt.*;

public class HotelManagementUI extends JFrame {

    public HotelManagementUI() {
        setTitle("Hotel Management System");
        setSize(500, 400);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JLabel title = new JLabel("Hotel Management System", JLabel.CENTER);
        title.setFont(new Font("Arial", Font.BOLD, 20));
        add(title, BorderLayout.NORTH);

        JPanel panel = new JPanel(new GridLayout(5, 1, 10, 10));

        JButton bookBtn = new JButton("Book Room");
        JButton viewBtn = new JButton("View Rooms");
        JButton foodBtn = new JButton("Order Food");
        JButton checkoutBtn = new JButton("Checkout");
        JButton exitBtn = new JButton("Exit");

        panel.add(bookBtn);
        panel.add(viewBtn);
        panel.add(foodBtn);
        panel.add(checkoutBtn);
        panel.add(exitBtn);

        add(panel, BorderLayout.CENTER);

        bookBtn.addActionListener(e -> bookRoom());
        viewBtn.addActionListener(e -> viewRooms());
        foodBtn.addActionListener(e -> orderFood());
        checkoutBtn.addActionListener(e -> checkout());
        exitBtn.addActionListener(e -> System.exit(0));
    }

    void bookRoom() {
        JTextField name = new JTextField();
        String[] rooms = {"Single", "Double"};

        JPanel p = new JPanel(new GridLayout(0,1));
        p.add(new JLabel("Customer Name:"));
        p.add(name);
        p.add(new JLabel("Room Type:"));
        p.add(new JComboBox<>(rooms));

        int result = JOptionPane.showConfirmDialog(
                this, p, "Book Room",
                JOptionPane.OK_CANCEL_OPTION);

        if (result == JOptionPane.OK_OPTION) {
            JOptionPane.showMessageDialog(this,
                    "Room booked successfully for " + name.getText());
        }
    }

    void viewRooms() {
        JTextArea area = new JTextArea(8, 30);
        area.setText(
                "Room 101 - Single - Available\n" +
                "Room 102 - Double - Occupied\n" +
                "Room 103 - Single - Available\n"
        );
        area.setEditable(false);

        JOptionPane.showMessageDialog(this,
                new JScrollPane(area),
                "Room Status",
                JOptionPane.INFORMATION_MESSAGE);
    }

    void orderFood() {
        String[] food = {"Tea", "Coffee", "Meals", "Sandwich"};
        String choice = (String) JOptionPane.showInputDialog(
                this,
                "Select Food Item",
                "Food Order",
                JOptionPane.PLAIN_MESSAGE,
                null,
                food,
                food[0]);

        if (choice != null) {
            JOptionPane.showMessageDialog(this,
                    choice + " ordered successfully");
        }
    }

    void checkout() {
        JOptionPane.showMessageDialog(this,
                "Checkout completed.\nThank you!",
                "Checkout",
                JOptionPane.INFORMATION_MESSAGE);
    }

    public static void main(String[] args) {
        new HotelManagementUI().setVisible(true);
    }
}

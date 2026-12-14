/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */

package com.mycompany.lobbook;


import java.awt.*; 
import java.sql.*;
import java.time.LocalDate;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class LobBook extends JFrame {

    String url = "jdbc:sqlite:labbook.db";
    String[] times = {"F08:00-10:00", "10:00-12:00",
                      "12:00-14:00", "14:00-16:00"};

    JTextField date = new JTextField(LocalDate.now().toString(), 10);
    JTextField student = new JTextField(10);
    JComboBox<String> room = new JComboBox<>();
    JComboBox<String> time = new JComboBox<>(times);

    DefaultTableModel available = new DefaultTableModel(
        new String[]{"Room", "Capacity", "08-10", "10-12", "12-14", "14-16"}, 0);

    DefaultTableModel bookings = new DefaultTableModel(
        new String[]{"ID", "Room", "Date", "Time", "Student"}, 0);

    JTable table1 = new JTable(available);
    JTable table2 = new JTable(bookings);

    Connection connect() throws SQLException {
        return DriverManager.getConnection(url);
    }

    public LobBook() {
        setTitle("LabBook");
        setSize(900, 600);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        database();

        JPanel top = new JPanel();
        top.add(new JLabel("Date:"));
        top.add(date);
        top.add(new JLabel("Room:"));
        top.add(room);
        top.add(new JLabel("Time:"));
        top.add(time);
        top.add(new JLabel("Student ID:"));
        top.add(student);

        JButton check = new JButton("Check");
        JButton book = new JButton("Book");
        JButton view = new JButton("My Bookings");
        JButton cancel = new JButton("Cancel");

        JPanel buttons = new JPanel();
        buttons.add(check);
        buttons.add(book);
        buttons.add(view);
        buttons.add(cancel);

        JPanel center = new JPanel(new GridLayout(2, 1));
        center.add(new JScrollPane(table1));
        center.add(new JScrollPane(table2));

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);

        check.addActionListener(e -> refresh());
        book.addActionListener(e -> bookRoom());
        view.addActionListener(e -> viewBookings());
        cancel.addActionListener(e -> cancelBooking());

        loadRooms();
        refresh();
    }

    void database() {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS rooms (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT UNIQUE, capacity INTEGER)");

            s.execute("CREATE TABLE IF NOT EXISTS bookings (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "room_id INTEGER, booking_date TEXT, " +
                "time_slot TEXT, student_id TEXT, " +
                "UNIQUE(room_id, booking_date, time_slot))");

            String sql = "INSERT OR IGNORE INTO rooms(name,capacity) VALUES(?,?)";
            try (PreparedStatement p = c.prepareStatement(sql)) {
                String[][] data = {
                    {"Computer Lab A", "30"},
                    {"Computer Lab B", "25"},
                    {"Study Room 1", "6"},
                    {"Study Room 2", "8"}
                };

                for (String[] r : data) {
                    p.setString(1, r[0]);
                    p.setInt(2, Integer.parseInt(r[1]));
                    p.executeUpdate();
                }
            }
        } catch (Exception e) {
            error(e.getMessage());
        }
    }

    void loadRooms() {
        try (Connection c = connect();
             ResultSet r = c.createStatement().executeQuery(
                 "SELECT name FROM rooms")) {
            while (r.next()) room.addItem(r.getString(1));
        } catch (Exception e) {
            error(e.getMessage());
        }
    }

    boolean valid() {
        try {
            LocalDate d = LocalDate.parse(date.getText().trim());
            if (d.isBefore(LocalDate.now())) throw new Exception();
            if (!student.getText().matches("\\d{6,12}"))
                throw new Exception();
            return true;
        } catch (Exception e) {
            error("Check the date and Student ID.");
            return false;
        }
    }

    void refresh() {
        available.setRowCount(0);

        try (Connection c = connect();
             ResultSet r = c.createStatement().executeQuery(
                 "SELECT id,name,capacity FROM rooms")) {

            while (r.next()) {
                int id = r.getInt("id");
                String[] row = {
                    r.getString("name"),
                    r.getString("capacity"),
                    "Available", "Available", "Available", "Available"
                };

                String sql = "SELECT time_slot FROM bookings " +
                             "WHERE room_id=? AND booking_date=?";

                try (PreparedStatement p = c.prepareStatement(sql)) {
                    p.setInt(1, id);
                    p.setString(2, date.getText().trim());

                    ResultSet b = p.executeQuery();
                    while (b.next()) {
                        for (int i = 0; i < times.length; i++) {
                            if (times[i].equals(b.getString(1)))
                                row[i + 2] = "Booked";
                        }
                    }
                }
                available.addRow(row);
            }
        } catch (Exception e) {
            error(e.getMessage());
        }
    }

    void bookRoom() {
        if (!valid()) return;

        try (Connection c = connect()) {
            String sql = "INSERT INTO bookings " +
                "(room_id,booking_date,time_slot,student_id) " +
                "VALUES((SELECT id FROM rooms WHERE name=?),?,?,?)";

            try (PreparedStatement p = c.prepareStatement(sql)) {
                p.setString(1, room.getSelectedItem().toString());
                p.setString(2, date.getText().trim());
                p.setString(3, time.getSelectedItem().toString());
                p.setString(4, student.getText().trim());
                p.executeUpdate();
            }

            JOptionPane.showMessageDialog(this, "Booking successful!");
            refresh();
            viewBookings();

        } catch (Exception e) {
            error("Room already booked or booking failed.");
        }
    }

    void viewBookings() {
        if (!student.getText().matches("\\d{6,12}")) {
            error("Enter a valid Student ID.");
            return;
        }

        bookings.setRowCount(0);

        String sql = "SELECT b.id,r.name,b.booking_date," +
            "b.time_slot,b.student_id FROM bookings b " +
            "JOIN rooms r ON b.room_id=r.id WHERE b.student_id=?";

        try (Connection c = connect();
             PreparedStatement p = c.prepareStatement(sql)) {

            p.setString(1, student.getText().trim());
            ResultSet r = p.executeQuery();

            while (r.next()) {
                bookings.addRow(new Object[]{
                    r.getInt(1), r.getString(2), r.getString(3),
                    r.getString(4), r.getString(5)
                });
            }
        } catch (Exception e) {
            error(e.getMessage());
        }
    }

    void cancelBooking() {
        int row = table2.getSelectedRow();

        if (row == -1) {
            error("Select a booking first.");
            return;
        }

        String sql = "DELETE FROM bookings WHERE id=? AND student_id=?";

        try (Connection c = connect();
             PreparedStatement p = c.prepareStatement(sql)) {

            p.setInt(1, (int) bookings.getValueAt(row, 0));
            p.setString(2, student.getText().trim());

            if (p.executeUpdate() > 0) {
                JOptionPane.showMessageDialog(this, "Booking cancelled!");
                viewBookings();
                refresh();
            }
        } catch (Exception e) {
            error(e.getMessage());
        }
    }

    void error(String msg) {
        JOptionPane.showMessageDialog(this, msg);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LobBook().setVisible(true));
    }
}
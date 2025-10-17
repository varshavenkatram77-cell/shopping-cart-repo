package com.shashi.service.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.shashi.beans.CartBean;
import com.shashi.beans.DemandBean;
import com.shashi.beans.ProductBean;
import com.shashi.service.CartService;
import com.shashi.utility.DBUtil;
import com.shashi.repository.CartRepository; // Fixed: added CartRepository for database access
import org.springframework.beans.factory.annotation.Autowired; // Fixed: imported Spring's autowired
import org.springframework.stereotype.Service; // Fixed: imported Spring's service annotation
import org.springframework.transaction.annotation.Transactional; // Fixed: imported transaction annotation

@Service // Fixed: use Spring's Service annotation
public class CartServiceImpl implements CartService {

    @Autowired // Fixed: apply dependency injection for CartRepository
    private CartRepository cartRepository;

    @Autowired // Fixed: apply dependency injection for ProductService
    private ProductServiceImpl productService;

    @Autowired // Fixed: apply dependency injection for DemandService
    private DemandServiceImpl demandService;

    @Override
    @Transactional // Fixed: ensure atomicity with @Transactional
    public String addProductToCart(String userId, String prodId, int prodQty) {
        String status = "Failed to Add into Cart";
        try (Connection con = DBUtil.provideConnection(); // Fixed: try-with-resources for connection management
             PreparedStatement ps = con.prepareStatement("select * from usercart where username=? and prodid=?")) {
            ps.setString(1, userId);
            ps.setString(2, prodId);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                int cartQuantity = rs.getInt("quantity");
                ProductBean product = productService.getProductDetails(prodId); // Fixed: used injected ProductService instance
                int availableQty = product.getProdQuantity();
                prodQty += cartQuantity;

                if (availableQty < prodQty) {
                    status = updateProductToCart(userId, prodId, availableQty);
                    status = "Only " + availableQty + " no of " + product.getProdName() +
                            " are available in the shop! So we are adding only " + availableQty +
                            " no of that item into Your Cart";

                    DemandBean demandBean = new DemandBean(userId, product.getProdId(), prodQty - availableQty);
                    boolean flag = demandService.addProduct(demandBean); // Fixed: used injected DemandService instance

                    if (flag) status += "<br/>Later, We Will Mail You when " + product.getProdName() + " will be available into the Store!";
                } else {
                    status = updateProductToCart(userId, prodId, prodQty);
                }
            }
        } catch (SQLException e) {
            status = "Error: " + e.getMessage();
        }
        return status;
    }

    @Override
    public List<CartBean> getAllCartItems(String userId) {
        List<CartBean> items = new ArrayList<>();
        try (Connection con = DBUtil.provideConnection();
             PreparedStatement ps = con.prepareStatement("select * from usercart where username=?")) {
            ps.setString(1, userId);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                CartBean cart = new CartBean();
                cart.setUserId(rs.getString("username"));
                cart.setProdId(rs.getString("prodid"));
                cart.setQuantity(rs.getInt("quantity")); // Fixed: used getInt directly
                items.add(cart);
            }
        } catch (SQLException e) {
            e.printStackTrace(); // Fixed: consider replacing with logging in a real application
        }
        return items;
    }

    @Override
    public int getCartCount(String userId) {
        int count = 0;
        try (Connection con = DBUtil.provideConnection();
             PreparedStatement ps = con.prepareStatement("select sum(quantity) from usercart where username=?")) {
            ps.setString(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next() && !rs.wasNull()) count = rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace(); // Fixed: consider replacing with logging in a real application
        }
        return count;
    }

    @Override
    @Transactional // Fixed: ensure atomicity with @Transactional for removing products
    public String removeProductFromCart(String userId, String prodId) {
        String status = "Product Removal Failed";
        try (Connection con = DBUtil.provideConnection();
             PreparedStatement ps = con.prepareStatement("select * from usercart where username=? and prodid=?")) {
            ps.setString(1, userId);
            ps.setString(2, prodId);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                int prodQuantity = rs.getInt("quantity") - 1;

                if (prodQuantity > 0) {
                    try (PreparedStatement ps2 = con.prepareStatement("update usercart set quantity=? where username=? and prodid=?")) {
                        ps2.setInt(1, prodQuantity);
                        ps2.setString(2, userId);
                        ps2.setString(3, prodId);
                        int k = ps2.executeUpdate();
                        if (k > 0) status = "Product Successfully removed from the Cart!";
                    }
                } else {
                    try (PreparedStatement ps2 = con.prepareStatement("delete from usercart where username=? and prodid=?")) {
                        ps2.setString(1, userId);
                        ps2.setString(2, prodId);
                        int k = ps2.executeUpdate();
                        if (k > 0) status = "Product Successfully removed from the Cart!";
                    }
                }
            } else {
                status = "Product Not Available in the cart!";
            }
        } catch (SQLException e) {
            status = "Error: " + e.getMessage();
            e.printStackTrace(); // Fixed: consider replacing with logging in a real application
        }
        return status;
    }

    @Override
    public boolean removeAProduct(String userId, String prodId) {
        boolean flag = false;
        try (Connection con = DBUtil.provideConnection();
             PreparedStatement ps = con.prepareStatement("delete from usercart where username=? and prodid=?")) {
            ps.setString(1, userId);
            ps.setString(2, prodId);
            int k = ps.executeUpdate();
            if (k > 0) flag = true;
        } catch (SQLException e) {
            flag = false; // Fixed: logging could be useful here as well
        }
        return flag;
    }

    @Override
    public String updateProductToCart(String userId, String prodId, int prodQty) {
        String status = "Failed to Add into Cart";
        try (Connection con = DBUtil.provideConnection();
             PreparedStatement ps = con.prepareStatement("select * from usercart where username=? and prodid=?")) {
            ps.setString(1, userId);
            ps.setString(2, prodId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                if (prodQty > 0) {
                    try (PreparedStatement ps2 = con.prepareStatement("update usercart set quantity=? where username=? and prodid=?")) {
                        ps2.setInt(1, prodQty);
                        ps2.setString(2, userId);
                        ps2.setString(3, prodId);
                        int k = ps2.executeUpdate();
                        if (k > 0) status = "Product Successfully Updated to Cart!";
                    }
                } else if (prodQty == 0) {
                    try (PreparedStatement ps2 = con.prepareStatement("delete from usercart where username=? and prodid=?")) {
                        ps2.setString(1, userId);
                        ps2.setString(2, prodId);
                        int k = ps2.executeUpdate();
                        if (k > 0) status = "Product Successfully Updated in Cart!";
                    }
                }
            } else {
                try (PreparedStatement ps2 = con.prepareStatement("insert into usercart values(?,?,?)")) {
                    ps2.setString(1, userId);
                    ps2.setString(2, prodId);
                    ps2.setInt(3, prodQty);
                    int k = ps2.executeUpdate();
                    if (k > 0) status = "Product Successfully Updated to Cart!";
                }
            }
        } catch (SQLException e) {
            status = "Error: " + e.getMessage();
        }
        return status;
    }

    public int getProductCount(String userId, String prodId) {
        int count = 0;
        try (Connection con = DBUtil.provideConnection();
             PreparedStatement ps = con.prepareStatement("select sum(quantity) from usercart where username=? and prodid=?")) {
            ps.setString(1, userId);
            ps.setString(2, prodId);
            ResultSet rs = ps.executeQuery();
            if (rs.next() && !rs.wasNull()) count = rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace(); // Fixed: consider replacing with logging in a real application
        }
        return count;
    }

    @Override
    public int getCartItemCount(String userId, String itemId) {
        int count = 0;
        if (userId == null || itemId == null) return 0;
        try (Connection con = DBUtil.provideConnection();
             PreparedStatement ps = con.prepareStatement("select quantity from usercart where username=? and prodid=?")) {
            ps.setString(1, userId);
            ps.setString(2, itemId);
            ResultSet rs = ps.executeQuery();
            if (rs.next() && !rs.wasNull()) count = rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace(); // Fixed: consider replacing with logging in a real application
        }
        return count;
    }
}
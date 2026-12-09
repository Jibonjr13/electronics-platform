package com.electronics.backend.service;

import com.electronics.backend.dto.WishlistResponse;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.Wishlist;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.WishlistRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public WishlistService(
            WishlistRepository wishlistRepository,
            UserRepository userRepository,
            ProductRepository productRepository
    ) {
        this.wishlistRepository = wishlistRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public WishlistResponse addToWishlist(String email, Long productId) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found"
                ));

        if (!product.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Inactive product cannot be added to wishlist"
            );
        }

        if (wishlistRepository.existsByUser_IdAndProduct_Id(
                user.getId(), productId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product already exists in wishlist"
            );
        }

        Wishlist wishlist = new Wishlist();
        wishlist.setUser(user);
        wishlist.setProduct(product);

        return toResponse(wishlistRepository.save(wishlist));
    }

    @Transactional(readOnly = true)
    public List<WishlistResponse> getWishlist(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));

        return wishlistRepository.findAllByUser_Id(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void removeFromWishlist(String email, Long productId) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));

        Wishlist wishlist = wishlistRepository
                .findByUser_IdAndProduct_Id(user.getId(), productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found in wishlist"
                ));

        wishlistRepository.delete(wishlist);
    }

    private WishlistResponse toResponse(Wishlist wishlist) {

        Product product = wishlist.getProduct();

        return new WishlistResponse(
                wishlist.getId(),
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getSku(),
                product.getPrice(),
                product.getStockQuantity(),
                product.getImageUrl(),
                product.getBrand().getName(),
                product.isActive(),
                wishlist.getCreatedAt()
        );
    }
}
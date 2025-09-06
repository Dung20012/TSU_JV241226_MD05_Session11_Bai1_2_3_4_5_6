package com.example.controller;

import com.example.entity.Product;
import org.apache.commons.io.input.ReversedLinesFileReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private static final Logger logger = LoggerFactory.getLogger(ProductController.class);

    private final Map<Long, Product> productStore = new HashMap<>();
    private Long idCounter = 1L; // biến đếm id tự tăng

    @GetMapping
    public ResponseEntity<Map<String, Object>> getProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(required = false) String keyword) {
        try {
            // Nếu có keyword thì lọc theo tên (ignore case)
            List<Product> filteredProducts = new ArrayList<>(productStore.values());
            if (keyword != null && !keyword.isBlank()) {
                filteredProducts = filteredProducts.stream()
                        .filter(p -> p.getName() != null &&
                                p.getName().toLowerCase().contains(keyword.toLowerCase()))
                        .toList();

                // Ghi log tìm kiếm
                logger.info("Search product: {}", keyword);
            }

            int total = filteredProducts.size();

            // Phân trang (page, size)
            int fromIndex = page * size;
            int toIndex = Math.min(fromIndex + size, total);
            List<Product> pageContent = new ArrayList<>();
            if (fromIndex < toIndex) {
                pageContent = filteredProducts.subList(fromIndex, toIndex);
            }

            // Log số lượng sản phẩm lấy được
            logger.info("Lấy danh sách sản phẩm thành công. Tổng số sản phẩm tìm thấy = {}", total);

            // Trả về JSON có phân trang
            Map<String, Object> response = new HashMap<>();
            response.put("page", page);
            response.put("size", size);
            response.put("total", total);
            response.put("products", pageContent);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Lỗi khi lấy danh sách sản phẩm: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body(null);
        }
    }

    @PostMapping("/add")
    public ResponseEntity<String> addProduct(@RequestBody Product product) {
        try {
            // Gán id tự tăng
            product.setId(idCounter++);
            productStore.put(product.getId(), product);

            logger.info("Thêm sản phẩm: id={}, name={}, price={}, stock={}, image={}",
                    product.getId(), product.getName(), product.getPrice(),
                    product.getStock(), product.getImage());

            return ResponseEntity.ok("Sản phẩm đã được thêm thành công! (id=" + product.getId() + ")");
        } catch (Exception e) {
            logger.error("Lỗi khi thêm sản phẩm: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body("Thêm sản phẩm thất bại!");
        }
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<String> updateProduct(@PathVariable Long id, @RequestBody Product newProduct) {
        try {
            Product oldProduct = productStore.get(id);
            if (oldProduct == null) {
                logger.error("Không tìm thấy sản phẩm id={}", id);
                return ResponseEntity.notFound().build();
            }

            logger.debug("Trước khi cập nhật: {}", oldProduct);

            oldProduct.setName(newProduct.getName());
            oldProduct.setPrice(newProduct.getPrice());
            oldProduct.setStock(newProduct.getStock());
            oldProduct.setImage(newProduct.getImage());

            logger.debug("Sau khi cập nhật: {}", oldProduct);

            return ResponseEntity.ok("Cập nhật sản phẩm thành công!");
        } catch (Exception e) {
            logger.error("Lỗi khi cập nhật sản phẩm id={}: {}", id, e.getMessage(), e);
            return ResponseEntity.status(500).body("Cập nhật sản phẩm thất bại!");
        }
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteProduct(@PathVariable Long id) {
        try {
            Product product = productStore.remove(id);
            if (product == null) {
                logger.error("Xóa thất bại! Không tìm thấy sản phẩm id={}", id);
                return ResponseEntity.notFound().build();
            }

            logger.info("Đã xóa sản phẩm thành công! id={}, name={}", product.getId(), product.getName());
            return ResponseEntity.ok("Sản phẩm đã được xóa thành công!");
        } catch (Exception e) {
            logger.error("Lỗi khi xóa sản phẩm id={}: {}", id, e.getMessage(), e);
            return ResponseEntity.status(500).body("Xóa sản phẩm thất bại!");
        }
    }

    // API gợi ý sản phẩm dựa trên từ khóa tìm kiếm cuối cùng trong log
    @GetMapping("/productSuggestions")
    public ResponseEntity<List<Product>> getProductSuggestions() {
        try {
            File logFile = new File("app.log");
            if (!logFile.exists()) {
                logger.warn("Không tìm thấy file log: {}", logFile.getAbsolutePath());
                return ResponseEntity.ok(Collections.emptyList());
            }

            String lastKeyword = null;
            try (ReversedLinesFileReader reader = new ReversedLinesFileReader(logFile, StandardCharsets.UTF_8)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("Search product :")) {
                        // Tách từ khóa (loại bỏ prefix "Search product :")
                        lastKeyword = line.substring(line.indexOf("Search product :") + "Search product :".length()).trim();
                        break;
                    }
                }
            }

            if (lastKeyword == null || lastKeyword.isEmpty()) {
                logger.info("Không tìm thấy từ khóa tìm kiếm nào trong log.");
                return ResponseEntity.ok(Collections.emptyList());
            }

            logger.info("Từ khóa tìm kiếm cuối cùng trong log: {}", lastKeyword);

            final String keywordFinal = lastKeyword.toLowerCase();

            // Lọc sản phẩm trong bộ nhớ, giới hạn 10
            List<Product> suggestions = productStore.values().stream()
                    .filter(p -> p.getName() != null &&
                            p.getName().toLowerCase().contains(keywordFinal))
                    .limit(10)
                    .toList();

            return ResponseEntity.ok(suggestions);
        } catch (Exception e) {
            logger.error("Lỗi khi lấy danh sách sản phẩm gợi ý: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body(Collections.emptyList());
        }
    }
}

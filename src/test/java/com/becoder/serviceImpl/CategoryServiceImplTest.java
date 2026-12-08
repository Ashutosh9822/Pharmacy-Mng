package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.CategoryRequest;
import com.becoder.dto.CategoryResponse;
import com.becoder.entity.Category;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.User;
import com.becoder.exception.CategoryNotFoundException;
import com.becoder.repository.CategoryRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

	@Mock
	private CategoryRepository categoryRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private CategoryServiceImpl categoryService;

	private Pharmacy pharmacy;
	private User user;

	@BeforeEach
	void setUp() {

		pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setPharmacyName("Pharmacy A");
		pharmacy.setActive(true);

		user = new User();
		user.setId(10L);
		user.setFullName("Pharmacy Owner");
		user.setPharmacy(pharmacy);
	}

	@Test
	void createCategory_ShouldCreateCategorySuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);
		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(categoryRepository.existsByNameIgnoreCaseAndPharmacy_Id("Medicines", 1L)).thenReturn(false);

		CategoryRequest request = new CategoryRequest();
		request.setName("  Medicines  ");
		request.setDescription("General medicines");

		when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> {

			Category saved = invocation.getArgument(0);
			saved.setId(100L);

			return saved;
		});

		CategoryResponse response = categoryService.createCategory(request);

		assertNotNull(response);
		assertEquals(100L, response.getId());
		assertEquals("Medicines", response.getName());
		assertEquals("General medicines", response.getDescription());

		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		verify(categoryRepository, times(1)).save(any(Category.class));
	}

	@Test
	void createCategory_ShouldThrowException_WhenCategoryNameAlreadyExists() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.existsByNameIgnoreCaseAndPharmacy_Id("Medicines", 1L)).thenReturn(true);

		CategoryRequest request = new CategoryRequest();
		request.setName(" Medicines ");
		request.setDescription("General medicines");

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> categoryService.createCategory(request));

		assertEquals("An active record with this category name already exists", exception.getMessage());

		verify(categoryRepository, never()).save(any(Category.class));
	}

	@Test
	void createCategory_ShouldCreateInactiveCategory_WhenIsActiveIsFalse() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);
		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(categoryRepository.existsByNameIgnoreCaseAndPharmacy_Id("Surgical", 1L)).thenReturn(false);

		CategoryRequest request = new CategoryRequest();
		request.setName("Surgical");
		request.setDescription("Surgical products");
		request.setIsActive(false);

		when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> {
			Category saved = invocation.getArgument(0);
			saved.setId(101L);
			return saved;
		});

		CategoryResponse response = categoryService.createCategory(request);

		assertNotNull(response);
		assertEquals("Surgical", response.getName());
		assertFalse(response.isActive());
		assertFalse(response.isDeleted());

		verify(categoryRepository, times(1)).save(any(Category.class));
	}

	@Test
	void getAllCategories_ShouldReturnCategoriesForCurrentPharmacy() {

		Category category1 = new Category();
		category1.setId(1L);
		category1.setName("Medicines");
		category1.setDescription("General medicines");
		category1.setActive(true);
		category1.setDeleted(false);

		Category category2 = new Category();
		category2.setId(2L);
		category2.setName("Surgical");
		category2.setDescription("Surgical products");
		category2.setActive(false);
		category2.setDeleted(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByPharmacy_IdAndIsDeletedFalse(1L))
				.thenReturn(new ArrayList<>(Arrays.asList(category1, category2)));

		List<CategoryResponse> responses = categoryService.getAllCategories();

		assertNotNull(responses);
		assertEquals(2, responses.size());

		assertEquals("Medicines", responses.get(0).getName());
		assertTrue(responses.get(0).isActive());

		assertEquals("Surgical", responses.get(1).getName());
		assertFalse(responses.get(1).isActive());

		verify(categoryRepository, times(1)).findByPharmacy_IdAndIsDeletedFalse(1L);
	}

	@Test
	void getCategoryById_ShouldReturnCategorySuccessfully() {

		Category category = new Category();
		category.setId(10L);
		category.setName("Antibiotics");
		category.setDescription("Antibiotic medicines");
		category.setActive(true);
		category.setDeleted(false);
		category.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(10L, 1L))
				.thenReturn(java.util.Optional.of(category));

		CategoryResponse response = categoryService.getCategoryById(10L);

		assertNotNull(response);
		assertEquals(10L, response.getId());
		assertEquals("Antibiotics", response.getName());
		assertEquals("Antibiotic medicines", response.getDescription());
		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		verify(categoryRepository, times(1)).findByIdAndPharmacy_IdAndIsDeletedFalse(10L, 1L);
	}

	@Test
	void getCategoryById_ShouldThrowException_WhenCategoryDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L))
				.thenReturn(java.util.Optional.empty());

		CategoryNotFoundException exception = assertThrows(CategoryNotFoundException.class,
				() -> categoryService.getCategoryById(999L));

		assertEquals("Category not found with id: 999", exception.getMessage());

		verify(categoryRepository, never()).save(any(Category.class));
	}

	@Test
	void updateCategory_ShouldUpdateCategorySuccessfully() {

		Category category = new Category();
		category.setId(10L);
		category.setName("General");
		category.setDescription("Old description");
		category.setActive(true);
		category.setDeleted(false);
		category.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(10L, 1L))
				.thenReturn(java.util.Optional.of(category));

		when(categoryRepository.existsByNameIgnoreCaseAndPharmacy_Id("Surgical", 1L)).thenReturn(false);

		CategoryRequest request = new CategoryRequest();
		request.setName(" Surgical ");
		request.setDescription("Surgical products");
		request.setIsActive(false);

		when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CategoryResponse response = categoryService.updateCategory(10L, request);

		assertNotNull(response);
		assertEquals(10L, response.getId());
		assertEquals("Surgical", response.getName());
		assertEquals("Surgical products", response.getDescription());
		assertFalse(response.isActive());
		assertFalse(response.isDeleted());

		assertEquals(1L, category.getPharmacy().getId());

		verify(categoryRepository, times(1)).save(category);
	}

	@Test
	void updateCategory_ShouldPreserveActiveStatus_WhenIsActiveIsNull() {

		Category category = new Category();
		category.setId(10L);
		category.setName("General");
		category.setDescription("Old description");
		category.setActive(false);
		category.setDeleted(false);
		category.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(10L, 1L))
				.thenReturn(java.util.Optional.of(category));

		when(categoryRepository.existsByNameIgnoreCaseAndPharmacy_Id("Updated General", 1L)).thenReturn(false);

		CategoryRequest request = new CategoryRequest();
		request.setName("Updated General");
		request.setDescription("Updated description");
		request.setIsActive(null);

		when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CategoryResponse response = categoryService.updateCategory(10L, request);

		assertNotNull(response);
		assertEquals("Updated General", response.getName());
		assertEquals("Updated description", response.getDescription());

		assertFalse(response.isActive());
		assertFalse(response.isDeleted());

		verify(categoryRepository, times(1)).save(category);
	}

	@Test
	void updateCategory_ShouldThrowException_WhenCategoryNameAlreadyExists() {

		Category category = new Category();
		category.setId(10L);
		category.setName("General");
		category.setDescription("General medicines");
		category.setActive(true);
		category.setDeleted(false);
		category.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(10L, 1L))
				.thenReturn(java.util.Optional.of(category));

		when(categoryRepository.existsByNameIgnoreCaseAndPharmacy_Id("Surgical", 1L)).thenReturn(true);

		CategoryRequest request = new CategoryRequest();
		request.setName("Surgical");
		request.setDescription("Surgical products");

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> categoryService.updateCategory(10L, request));

		assertEquals("An active record with this category name already exists", exception.getMessage());

		verify(categoryRepository, never()).save(any(Category.class));
	}

	@Test
	void updateCategory_ShouldAllowExistingName_WhenNameIsUnchanged() {

		Category category = new Category();
		category.setId(10L);
		category.setName("General");
		category.setDescription("Old description");
		category.setActive(true);
		category.setDeleted(false);
		category.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(10L, 1L))
				.thenReturn(java.util.Optional.of(category));

		when(categoryRepository.existsByNameIgnoreCaseAndPharmacy_Id("General", 1L)).thenReturn(true);

		CategoryRequest request = new CategoryRequest();
		request.setName("General");
		request.setDescription("Updated description");

		when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CategoryResponse response = categoryService.updateCategory(10L, request);

		assertNotNull(response);
		assertEquals("General", response.getName());
		assertEquals("Updated description", response.getDescription());
		assertTrue(response.isActive());

		verify(categoryRepository, times(1)).save(category);
	}

	@Test
	void updateCategory_ShouldThrowException_WhenCategoryDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L))
				.thenReturn(java.util.Optional.empty());

		CategoryRequest request = new CategoryRequest();
		request.setName("Updated Category");
		request.setDescription("Updated description");

		CategoryNotFoundException exception = assertThrows(CategoryNotFoundException.class,
				() -> categoryService.updateCategory(999L, request));

		assertEquals("Category not found with id: 999", exception.getMessage());

		verify(categoryRepository, never()).save(any(Category.class));
	}

	@Test
	void deleteCategory_ShouldSoftDeleteCategorySuccessfully() {

		Category category = new Category();
		category.setId(10L);
		category.setName("General");
		category.setDescription("General medicines");
		category.setActive(true);
		category.setDeleted(false);
		category.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(10L, 1L))
				.thenReturn(java.util.Optional.of(category));

		categoryService.deleteCategory(10L);

		assertTrue(category.isDeleted());
		assertFalse(category.isActive());

		verify(categoryRepository, times(1)).save(category);
	}

	@Test
	void deleteCategory_ShouldThrowException_WhenCategoryDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L))
				.thenReturn(java.util.Optional.empty());

		CategoryNotFoundException exception = assertThrows(CategoryNotFoundException.class,
				() -> categoryService.deleteCategory(999L));

		assertEquals("Category not found with id: 999", exception.getMessage());

		verify(categoryRepository, never()).save(any(Category.class));
	}

	@Test
	void restoreCategory_ShouldRestoreDeletedCategorySuccessfully() {

		Category category = new Category();
		category.setId(10L);
		category.setName("General");
		category.setDescription("General medicines");
		category.setActive(false);
		category.setDeleted(true);
		category.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedTrue(10L, 1L))
				.thenReturn(java.util.Optional.of(category));

		when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CategoryResponse response = categoryService.restoreCategory(10L);

		assertNotNull(response);
		assertEquals(10L, response.getId());
		assertEquals("General", response.getName());

		assertFalse(response.isDeleted());
		assertTrue(response.isActive());

		verify(categoryRepository, times(1)).save(category);
	}

	@Test
	void restoreCategory_ShouldThrowException_WhenDeletedCategoryDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedTrue(999L, 1L))
				.thenReturn(java.util.Optional.empty());

		CategoryNotFoundException exception = assertThrows(CategoryNotFoundException.class,
				() -> categoryService.restoreCategory(999L));

		assertEquals("Deleted category not found with id: 999", exception.getMessage());

		verify(categoryRepository, never()).save(any(Category.class));
	}

	@Test
	void getActiveCategories_ShouldReturnOnlyActiveCategoriesForCurrentPharmacy() {

		Category category1 = new Category();
		category1.setId(1L);
		category1.setName("Medicines");
		category1.setDescription("General medicines");
		category1.setActive(true);
		category1.setDeleted(false);
		category1.setPharmacy(pharmacy);

		Category category2 = new Category();
		category2.setId(2L);
		category2.setName("Surgical");
		category2.setDescription("Surgical products");
		category2.setActive(true);
		category2.setDeleted(false);
		category2.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L))
				.thenReturn(new java.util.ArrayList<>(java.util.Arrays.asList(category1, category2)));

		List<CategoryResponse> responses = categoryService.getActiveCategories();

		assertNotNull(responses);
		assertEquals(2, responses.size());

		assertEquals("Medicines", responses.get(0).getName());
		assertTrue(responses.get(0).isActive());
		assertFalse(responses.get(0).isDeleted());

		assertEquals("Surgical", responses.get(1).getName());
		assertTrue(responses.get(1).isActive());
		assertFalse(responses.get(1).isDeleted());

		verify(categoryRepository, times(1)).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L);
	}
	
	

}
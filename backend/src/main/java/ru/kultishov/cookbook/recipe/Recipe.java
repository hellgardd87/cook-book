package ru.kultishov.cookbook.recipe;

import jakarta.persistence.*;
import ru.kultishov.cookbook.category.Category;
import ru.kultishov.cookbook.equipment.Equipment;
import ru.kultishov.cookbook.product.Product;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "recipes")
public class Recipe {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(nullable = false)
    private int servings;

    @Column(nullable = false)
    private int activeMinutes;

    @Column(nullable = false)
    private int totalMinutes;

    @Column(nullable = false)
    private boolean freezable;

    @Column(columnDefinition = "text")
    private String freezingNote;

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<RecipeIngredient> ingredients = new ArrayList<>();

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<RecipeStep> steps = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "recipe_categories", joinColumns = @JoinColumn(name = "recipe_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<Category> categories = new HashSet<>();

    @ManyToMany
    @JoinTable(name = "recipe_equipment", joinColumns = @JoinColumn(name = "recipe_id"),
            inverseJoinColumns = @JoinColumn(name = "equipment_id"))
    private Set<Equipment> equipment = new HashSet<>();

    protected Recipe() {}

    void changeDetails(String title, String description, int servings, int activeMinutes, int totalMinutes,
                       boolean freezable, String freezingNote) {
        this.title = title;
        this.description = description;
        this.servings = servings;
        this.activeMinutes = activeMinutes;
        this.totalMinutes = totalMinutes;
        this.freezable = freezable;
        this.freezingNote = freezingNote;
    }

    void replaceSteps(List<String> instructions) {
        int existing = Math.min(steps.size(), instructions.size());
        for (int index = 0; index < existing; index++) {
            steps.get(index).changeInstruction(instructions.get(index));
        }
        for (int index = existing; index < instructions.size(); index++) {
            steps.add(new RecipeStep(this, index + 1, instructions.get(index)));
        }
        steps.subList(instructions.size(), steps.size()).clear();
    }

    void replaceCategories(Collection<Category> categories) {
        this.categories.retainAll(categories);
        this.categories.addAll(categories);
    }

    void replaceEquipment(Collection<Equipment> equipment) {
        this.equipment.retainAll(equipment);
        this.equipment.addAll(equipment);
    }

    void addIngredient(Product product, BigDecimal amount, Unit unit, boolean toTaste) {
        ingredients.add(new RecipeIngredient(this, product, amount, unit, toTaste));
    }

    void removeOmittedIngredients(Set<Integer> retainedIds) {
        ingredients.removeIf(ingredient -> ingredient.getId() != null && !retainedIds.contains(ingredient.getId()));
    }

    public Integer getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public int getServings() {
        return servings;
    }

    public int getActiveMinutes() {
        return activeMinutes;
    }

    public int getTotalMinutes() {
        return totalMinutes;
    }

    public boolean isFreezable() {
        return freezable;
    }

    public String getFreezingNote() {
        return freezingNote;
    }

    public List<RecipeIngredient> getIngredients() {
        return ingredients;
    }

    public List<RecipeStep> getSteps() {
        return steps;
    }

    public Set<Category> getCategories() {
        return categories;
    }

    public Set<Equipment> getEquipment() {
        return equipment;
    }
}

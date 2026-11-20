package com.brewpos.config;

import com.brewpos.domain.Enums.Station;
import com.brewpos.domain.MenuItem;
import com.brewpos.domain.OptionGroup;
import com.brewpos.repo.MenuItemRepository;
import com.brewpos.repo.OptionGroupRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads a starter menu on first run (only when the menu is empty).
 * Every name and price here is a placeholder: edit them through /api/menu.
 */
@Component
public class DataSeeder implements CommandLineRunner {
    private final MenuItemRepository items;
    private final OptionGroupRepository groups;

    public DataSeeder(MenuItemRepository items, OptionGroupRepository groups) {
        this.items = items;
        this.groups = groups;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (items.count() > 0) return;

        OptionGroup drink = group("drink", "Drink extras",
                "Oat milk:0.50", "Almond milk:0.50", "Extra shot:0.80", "Decaf:0", "Vanilla syrup:0.50",
                "Caramel syrup:0.50", "Hazelnut syrup:0.50", "Whipped cream:0.50", "Marshmallows:0.40",
                "Chocolate sprinkles:0.30", "Extra hot:0", "Iced:0");
        OptionGroup special = group("special", "Specialty drink extras",
                "Oat milk:0.50", "Almond milk:0.50", "Extra shot:0.80", "Decaf:0", "Vanilla syrup:0.50",
                "Caramel syrup:0.50", "Hazelnut syrup:0.50", "Whipped cream:0.50", "Marshmallows:0.40",
                "Chocolate sprinkles:0.30", "Extra hot:0", "Iced:0",
                "Caramel drizzle:0.40", "Cinnamon:0", "Extra foam:0", "Upgrade to double shot:1.20");
        OptionGroup food = group("food", "Sandwich and food options",
                "NO cheese:0", "NO ham:0", "NO onion:0", "NO tomato:0", "NO sauce:0",
                "Extra cheese:0.80", "Add bacon:1.20", "Add avocado:1.00", "Add egg:0.80",
                "Gluten-free bread:0.60", "Toasted:0", "Sauce on the side:0", "Cut in half:0");
        OptionGroup bake = group("bake", "Pastry options",
                "Warm it up:0", "Add butter:0.30", "Add jam:0.30", "Add chocolate spread:0.40");

        List<MenuItem> menu = new ArrayList<>();
        // Hot coffee and tea (sizeable, barista)
        for (String[] d : new String[][] {
                {"Espresso", "Coffee", "2.20", "☕"}, {"Americano", "Coffee", "2.60", "☕"},
                {"Cappuccino", "Coffee", "3.40", "☕"}, {"Latte", "Coffee", "3.80", "🥛"},
                {"Flat white", "Coffee", "3.60", "☕"}, {"Macchiato", "Coffee", "2.80", "☕"},
                {"Mocha", "Coffee", "4.20", "🍫"}, {"Hot chocolate", "Coffee", "3.90", "🍫"},
                {"Green tea", "Tea", "2.80", "🍵"}, {"Black tea", "Tea", "2.60", "🍵"},
                {"Chamomile", "Tea", "2.80", "🌼"},
                {"Iced latte", "Cold", "4.00", "🧊"}, {"Frappé", "Cold", "4.20", "🥤"},
                {"Lemonade", "Cold", "3.20", "🍋"}, {"Orange juice", "Cold", "4.00", "🍊"}}) {
            menu.add(new MenuItem(d[0], d[1], d[2], d[3], Station.BARISTA, true, drink));
        }
        // Specialty coffees
        for (String[] d : new String[][] {
                {"Spanish latte", "4.50", "🥛"}, {"Caramel macchiato", "4.60", "🍯"},
                {"Cold brew", "4.20", "🧊"}, {"Pistachio latte", "5.20", "🥜"},
                {"Honey cinnamon latte", "4.60", "🍯"}, {"Pumpkin spice latte", "4.80", "🎃"}}) {
            menu.add(new MenuItem(d[0], "Specialty", d[1], d[2], Station.BARISTA, true, special));
        }
        menu.add(new MenuItem("Affogato", "Specialty", "4.80", "🍨", Station.BARISTA, false, special));
        menu.add(new MenuItem("Turkish coffee", "Specialty", "2.80", "☕", Station.BARISTA, false, special));

        // Bakery (kitchen)
        menu.add(new MenuItem("Croissant", "Bakery", "2.90", "🥐", Station.KITCHEN, false, bake));
        menu.add(new MenuItem("Banitsa", "Bakery", "2.40", "🥧", Station.KITCHEN, false, bake));
        menu.add(new MenuItem("Pain au chocolat", "Bakery", "3.20", "🥐", Station.KITCHEN, false, bake));
        menu.add(new MenuItem("Chocolate muffin", "Bakery", "3.10", "🧁", Station.KITCHEN, false, null));
        menu.add(new MenuItem("Cinnamon roll", "Bakery", "3.40", "🌀", Station.KITCHEN, false, null));
        menu.add(new MenuItem("Cheesecake slice", "Bakery", "4.50", "🍰", Station.KITCHEN, false, null));
        menu.add(new MenuItem("Baklava", "Bakery", "3.80", "🍯", Station.KITCHEN, false, null));

        // Food (kitchen)
        menu.add(new MenuItem("Club sandwich", "Food", "6.90", "🥪", Station.KITCHEN, false, food));
        menu.add(new MenuItem("Avocado toast", "Food", "7.50", "🥑", Station.KITCHEN, false, food));
        menu.add(new MenuItem("Ham & cheese toastie", "Food", "5.50", "🧀", Station.KITCHEN, false, food));
        menu.add(new MenuItem("Omelette", "Food", "6.50", "🍳", Station.KITCHEN, false, food));
        menu.add(new MenuItem("Caesar salad", "Food", "7.90", "🥗", Station.KITCHEN, false, food));

        items.saveAll(menu);
    }

    /** Each option is written as "Name:price". */
    private OptionGroup group(String code, String name, String... options) {
        OptionGroup g = new OptionGroup(code, name);
        for (String o : options) {
            int i = o.lastIndexOf(':');
            g.add(o.substring(0, i), o.substring(i + 1));
        }
        return groups.save(g);
    }
}

package net.borisshoes.ancestralarchetypes.gui;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.AnvilInputGui;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.borisshoes.ancestralarchetypes.*;
import net.borisshoes.ancestralarchetypes.misc.ArchetypeUtils;
import net.borisshoes.borislib.gui.GraphicalItem;
import net.borisshoes.borislib.gui.GuiHelper;
import net.borisshoes.borislib.gui.PagedGui;
import net.borisshoes.borislib.utils.TextUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.ColorCollection;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.MOD_ID;

public class ArchetypeEditorGui extends SimpleGui {
   
   private static final List<Step> CLASS_STEPS = List.of(Step.ID, Step.NAME, Step.DESCRIPTION, Step.COLOR, Step.ITEM);
   private static final List<Step> ARCHETYPE_STEPS = List.of(Step.ID, Step.NAME, Step.DESCRIPTION, Step.COLOR, Step.ITEM, Step.CLASS, Step.ENTITY_TYPE, Step.ABILITIES);
   private static final int[] CLASS_FIELD_SLOTS = {11, 12, 14, 15};
   private static final int[] ARCHETYPE_FIELD_SLOTS = {10, 11, 12, 13, 14, 15, 16};
   private static List<EntityType<?>> eggTypes;
   private static final Map<EntityType<?>, Item> EGGS = new HashMap<>();
   // DyeColor#getTextColor was removed in 26.4, these are its 26.3 values without the alpha channel
   private static final ColorCollection<Integer> DYE_TEXT_COLORS = new ColorCollection<>(
         0xFFFFFF, 0xFF681F, 0xFF00FF, 0x9AC0CD, 0xFFFF00, 0xBFFF00, 0xFF69B4, 0x808080,
         0xD3D3D3, 0x00FFFF, 0xA020F0, 0x0000FF, 0x8B4513, 0x00FF00, 0xFF0000, 0x000000
   );

   private final boolean forClass;
   private final Archetype editingClass;
   private final SubArchetype editingArchetype;
   private final Deque<Step> walkthrough = new ArrayDeque<>();
   private final Set<Step> changed = EnumSet.noneOf(Step.class);
   private boolean hubShowing = false;

   private String id;
   private Component name;
   private Component description;
   private int color;
   private ItemStackTemplate item;
   private Archetype parent;
   private EntityType<?> entityType;
   private final Set<ArchetypeAbility> abilities = new HashSet<>();

   private ArchetypeEditorGui(ServerPlayer player, boolean forClass, Archetype editingClass, SubArchetype editingArchetype){
      super(MenuType.GENERIC_9x3, player, false);
      this.forClass = forClass;
      this.editingClass = editingClass;
      this.editingArchetype = editingArchetype;
   }

   public static void createClass(ServerPlayer player){
      ArchetypeEditorGui gui = new ArchetypeEditorGui(player, true, null, null);
      gui.id = "";
      gui.name = Component.empty();
      gui.description = Component.empty();
      gui.color = 0xFFFFFF;
      gui.item = new ItemStackTemplate(Items.BOOK);
      gui.walkthrough.addAll(CLASS_STEPS);
      gui.next();
   }

   public static void createArchetype(ServerPlayer player){
      ArchetypeEditorGui gui = new ArchetypeEditorGui(player, false, null, null);
      gui.id = "";
      gui.name = Component.empty();
      gui.description = Component.empty();
      gui.color = 0xFFFFFF;
      gui.item = new ItemStackTemplate(Items.ARMOR_STAND);
      gui.walkthrough.addAll(ARCHETYPE_STEPS);
      gui.next();
   }

   public static void editClass(ServerPlayer player, Archetype archetype){
      ArchetypeEditorGui gui = new ArchetypeEditorGui(player, true, archetype, null);
      gui.id = archetype.id();
      gui.name = archetype.getName();
      gui.description = archetype.getRawDescription();
      gui.color = archetype.color();
      gui.item = archetype.displayItem();
      gui.openHub();
   }

   public static void editArchetype(ServerPlayer player, SubArchetype subArchetype){
      ArchetypeEditorGui gui = new ArchetypeEditorGui(player, false, null, subArchetype);
      gui.id = subArchetype.getId();
      gui.name = subArchetype.getName();
      gui.description = subArchetype.getRawDescription();
      gui.color = subArchetype.getColor();
      gui.item = subArchetype.getDisplayItem();
      gui.parent = subArchetype.getArchetype();
      gui.entityType = subArchetype.getEntityType();
      gui.abilities.addAll(subArchetype.getRawAbilities());
      gui.openHub();
   }

   public static void pickClassToEdit(ServerPlayer player){
      classPicker(player, null, ArchetypeSelectionGui.COLOR, "text.ancestralarchetypes.gui_title_edit_class", archetype -> editClass(player, archetype), null).show();
   }

   public static void pickArchetypeToEdit(ServerPlayer player){
      new ArchetypeSelectionGui(player, true, sub -> editArchetype(player, sub)).show();
   }

   private boolean creating(){
      return editingClass == null && editingArchetype == null;
   }
   
   private void next(){
      Step step = walkthrough.poll();
      if(step == null){
         openHub();
      }else{
         openStep(step);
      }
   }
   
   private void back(){
      walkthrough.clear();
      openHub();
   }

   private void set(Step step, Runnable apply){
      apply.run();
      changed.add(step);
      next();
   }

   private void openHub(){
      build();
      open();
   }

   private void leaveHub(){
      hubShowing = false;
   }

   private void openStep(Step step){
      leaveHub();
      switch(step){
         case ID -> new TextStep(this, step, id, false).open();
         case NAME -> new TextStep(this, step, name).open();
         case DESCRIPTION -> new TextStep(this, step, description).open();
         case COLOR -> new ColorStep(this).show();
         case ITEM -> new ItemStep(this).show();
         case CLASS -> classPicker(player, parent, color, "text.ancestralarchetypes.editor_class_title", archetype -> set(Step.CLASS, () -> parent = archetype), this::back).show();
         case ENTITY_TYPE -> entityPicker().show();
         case ABILITIES -> abilityPicker().show();
      }
   }

   private Component previewName(){
      return name.getString().isEmpty() ? Component.translatable("text.ancestralarchetypes.editor_unnamed") : name;
   }

   private void build(){
      hubShowing = true;
      setTitle(Component.translatable(creating()
            ? (forClass ? "text.ancestralarchetypes.editor_create_class" : "text.ancestralarchetypes.editor_create_archetype")
            : (forClass ? "text.ancestralarchetypes.editor_edit_class" : "text.ancestralarchetypes.editor_edit_archetype")));
      GuiHelper.outlineGUI(this, color, Component.empty());

      GuiElementBuilder preview = GuiElementBuilder.from(item.create()).hideDefaultTooltip().splitLines(false);
      preview.setName(previewName().copy().withColor(color));
      if(!forClass && parent != null){
         preview.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.gui_class", parent.getName()).withColor(parent.color())));
      }
      for(MutableComponent line : ArchetypeUtils.componentLines(player, description, parent != null ? parent.getName() : Component.translatable("text.ancestralarchetypes.archetype"))){
         preview.addLoreLine(line.withColor(TextUtils.getClosestFormatting(color)));
      }
      preview.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_id", id.isEmpty() ? "-" : id).withStyle(ChatFormatting.DARK_GRAY)));
      if(creating()){
         preview.addLoreLine(Component.empty());
         preview.addLoreLine(clickToChange());
         preview.setCallback(clickType -> openStep(Step.ID));
      }
      setSlot(4, preview);

      List<GuiElementBuilder> fields = new ArrayList<>();
      fields.add(field(Step.NAME, new ItemStack(Items.NAME_TAG), "name", textValue(name)));
      fields.add(field(Step.DESCRIPTION, new ItemStack(Items.WRITABLE_BOOK), "description", textValue(description)));
      fields.add(field(Step.COLOR, new ItemStack(Items.DYE.pick(closestDye(color))), "color", Component.literal(String.format("#%06X", color)).withColor(color)));
      fields.add(field(Step.ITEM, item.create(), "display_item", item.create().getHoverName().copy()));
      if(!forClass){
         fields.add(field(Step.CLASS, parent != null ? parent.displayItem().create() : GraphicalItem.withColor(GraphicalItem.CANCEL_COLOR, color), "class",
               parent != null ? parent.getName().withColor(parent.color()) : Component.translatable("text.ancestralarchetypes.none")));
         fields.add(field(Step.ENTITY_TYPE, entityType != null && egg(entityType) != null ? new ItemStack(egg(entityType)) : GraphicalItem.withColor(GraphicalItem.CANCEL_COLOR, color), "entity_type",
               entityType != null ? entityType.getDescription().copy() : Component.translatable("text.ancestralarchetypes.none")));
         GuiElementBuilder abilityField = field(Step.ABILITIES, new ItemStack(Items.ENCHANTED_BOOK), "abilities", Component.literal(String.valueOf(abilities.size())));
         abilities.stream().map(ability -> ArchetypeUtils.translatedText(player, ability.getName())).sorted().limit(12)
               .forEach(abilityName -> abilityField.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.list_item", abilityName).withStyle(ChatFormatting.DARK_AQUA))));
         if(abilities.size() > 12){
            abilityField.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_more", abilities.size() - 12).withStyle(ChatFormatting.DARK_AQUA)));
         }
         fields.add(abilityField);
      }
      int[] slots = forClass ? CLASS_FIELD_SLOTS : ARCHETYPE_FIELD_SLOTS;
      for(int i = 0; i < fields.size(); i++){
         setSlot(slots[i], fields.get(i));
      }

      setSlot(18, GuiElementBuilder.from(GraphicalItem.with(GraphicalItem.CANCEL)).hideDefaultTooltip().splitLines(false)
            .setName(Component.translatable("text.ancestralarchetypes.editor_cancel").withStyle(ChatFormatting.RED))
            .setCallback(clickType -> close()));

      List<Component> problems = problems();
      GuiElementBuilder confirm = GuiElementBuilder.from(GraphicalItem.with(problems.isEmpty() ? GraphicalItem.CONFIRM : GraphicalItem.CANCEL)).hideDefaultTooltip().splitLines(false)
            .setName(Component.translatable(creating() ? "text.ancestralarchetypes.editor_create" : "text.ancestralarchetypes.editor_save")
                  .withStyle(problems.isEmpty() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
      for(Component problem : problems){
         confirm.addLoreLine(TextUtils.removeItalics(problem.copy().withStyle(ChatFormatting.RED)));
      }
      if(problems.isEmpty()) confirm.setCallback(clickType -> save());
      setSlot(26, confirm);
   }

   private GuiElementBuilder field(Step step, ItemStack icon, String fieldName, Component value){
      GuiElementBuilder element = GuiElementBuilder.from(icon).hideDefaultTooltip().splitLines(false);
      element.setName(Component.translatable("text.ancestralarchetypes.editor_field", Component.translatable("text.ancestralarchetypes.field." + fieldName)).withColor(color));
      element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_value", value).withStyle(ChatFormatting.GRAY)));
      if(changed.contains(step) && !creating()){
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_changed").withStyle(ChatFormatting.YELLOW)));
         element.glow();
      }
      element.addLoreLine(Component.empty());
      element.addLoreLine(clickToChange());
      element.setCallback(clickType -> openStep(step));
      return element;
   }

   private static Component clickToChange(){
      return ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_click_change");
   }

   private static Component textValue(Component text){
      if(text.getContents() instanceof TranslatableContents contents){
         return Component.translatable("text.ancestralarchetypes.editor_key_value", text.copy(), contents.getKey());
      }
      return text.getString().isEmpty() ? Component.translatable("text.ancestralarchetypes.none") : text.copy();
   }

   private List<Component> problems(){
      List<Component> problems = new ArrayList<>();
      if(creating()){
         String error = idProblem(id);
         if(error != null) problems.add(Component.translatable(error, id));
      }else if(forClass ? ArchetypeLookup.getArchetype(id) != editingClass : ArchetypeLookup.getSubArchetype(id) != editingArchetype){
         problems.add(Component.translatable("text.ancestralarchetypes.editor_gone"));
      }
      if(name.getString().isBlank()) problems.add(Component.translatable("text.ancestralarchetypes.editor_need_name"));
      if(!forClass && (parent == null || ArchetypeLookup.getArchetype(parent.id()) != parent)){
         problems.add(Component.translatable("text.ancestralarchetypes.editor_need_class"));
      }
      return problems;
   }

   private String idProblem(String value){
      if(value.isEmpty()) return "text.ancestralarchetypes.editor_need_id";
      String error = ArchetypeLookup.idError(value);
      if(error != null) return error;
      if(forClass ? ArchetypeLookup.getArchetype(value) != null : ArchetypeLookup.getSubArchetype(value) != null){
         return forClass ? "command.ancestralarchetypes.class_exists" : "command.ancestralarchetypes.archetype_exists";
      }
      return null;
   }

   private void save(){
      if(!problems().isEmpty()){
         build();
         return;
      }
      leaveHub();
      close();
      Component message;
      if(creating() && forClass){
         Archetype archetype = new Archetype(id, false, name, description, item, color);
         if(!ArchetypeServerData.createClass(archetype)) return;
         message = Component.translatable("command.ancestralarchetypes.class_created", archetype.getName().withColor(color), id);
      }else if(creating()){
         SubArchetype subArchetype = new SubArchetype(id, false, name, description, entityType, item, color, parent, List.of());
         subArchetype.setAbilities(abilities);
         if(!ArchetypeServerData.createArchetype(subArchetype)) return;
         message = Component.translatable("command.ancestralarchetypes.archetype_created", subArchetype.getName().withColor(color), parent.getName().withColor(parent.color()), id);
      }else if(changed.isEmpty()){
         message = Component.translatable("text.ancestralarchetypes.editor_no_changes");
      }else if(forClass){
         if(changed.contains(Step.NAME)) editingClass.setName(name);
         if(changed.contains(Step.DESCRIPTION)) editingClass.setDescription(description);
         if(changed.contains(Step.COLOR)) editingClass.setColor(color);
         if(changed.contains(Step.ITEM)) editingClass.setDisplayItem(item);
         ArchetypeServerData.edited();
         message = Component.translatable("text.ancestralarchetypes.editor_class_saved", editingClass.getName().withColor(editingClass.color()));
      }else{
         SubArchetype sub = editingArchetype;
         if(changed.contains(Step.NAME)) sub.setName(name);
         if(changed.contains(Step.DESCRIPTION)) sub.setDescription(description);
         if(changed.contains(Step.COLOR)) sub.setColor(color);
         if(changed.contains(Step.ITEM)) sub.setDisplayItem(item);
         if(changed.contains(Step.CLASS)) sub.setArchetype(parent);
         if(changed.contains(Step.ENTITY_TYPE)) sub.setEntityType(entityType);
         if(changed.contains(Step.ABILITIES)){
            sub.setAbilities(abilities);
            ArchetypeServerData.changed(player.level().getServer(), sub);
         }else{
            ArchetypeServerData.edited();
         }
         message = Component.translatable("text.ancestralarchetypes.editor_archetype_saved", sub.getName().withColor(sub.getColor()));
      }
      player.sendSystemMessage(message.copy().withStyle(ChatFormatting.AQUA));
   }

   @Override
   public void afterRemoval(){
      super.afterRemoval();
      if(hubShowing && !reOpen){
         player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.editor_discarded").withStyle(ChatFormatting.GRAY));
      }
   }

   private static DyeColor closestDye(int color){
      DyeColor best = DyeColor.WHITE;
      double bestDistance = Double.MAX_VALUE;
      for(DyeColor dye : DyeColor.values()){
         int other = DYE_TEXT_COLORS.pick(dye);
         double dr = ((color >> 16) & 0xFF) - ((other >> 16) & 0xFF);
         double dg = ((color >> 8) & 0xFF) - ((other >> 8) & 0xFF);
         double db = (color & 0xFF) - (other & 0xFF);
         double distance = dr * dr + dg * dg + db * db;
         if(distance < bestDistance){
            bestDistance = distance;
            best = dye;
         }
      }
      return best;
   }

   private static Item egg(EntityType<?> type){
      eggTypes();
      return EGGS.get(type);
   }

   private static List<EntityType<?>> eggTypes(){
      if(eggTypes == null){
         List<EntityType<?>> types = new ArrayList<>();
         for(EntityType<?> type : BuiltInRegistries.ENTITY_TYPE){
            SpawnEggItem.byId(type).map(Holder::value).ifPresent(egg -> {
               EGGS.put(type, egg);
               types.add(type);
            });
         }
         eggTypes = types;
      }
      return eggTypes;
   }
   
   private static Picker<Archetype> classPicker(ServerPlayer player, Archetype selected, int color, String titleKey, Consumer<Archetype> onPick, Runnable onBack){
      Picker<Archetype> gui = new Picker<>(player, ArchetypeLookup.archetypes().stream().sorted(ArchetypeSelectionGui.classOrder(player)).toList(), color, onBack);
      gui.setTitle(Component.translatable(titleKey));
      gui.itemElemBuilder((archetype, index) -> {
         GuiElementBuilder element = GuiElementBuilder.from(archetype.displayItem().create()).hideDefaultTooltip().splitLines(false);
         element.setName(archetype.getName().withColor(archetype.color()));
         for(MutableComponent line : archetype.getDescriptionLines(player)){
            element.addLoreLine(line.withColor(TextUtils.getClosestFormatting(archetype.color())));
         }
         element.addLoreLine(TextUtils.removeItalics(Component.translatable(archetype.isBuiltIn() ? "text.ancestralarchetypes.gui_id_built_in" : "text.ancestralarchetypes.gui_id_custom", archetype.id()).withStyle(ChatFormatting.DARK_GRAY)));
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_class_members", ArchetypeLookup.subArchetypesOf(archetype).size()).withStyle(ChatFormatting.GRAY)));
         if(archetype.equals(selected)){
            element.glow();
            element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_selected").withStyle(ChatFormatting.GOLD)));
         }
         return element;
      });
      gui.elemClickFunction((archetype, index, clickType) -> gui.pick(() -> onPick.accept(archetype)));
      return gui;
   }

   private Picker<EntityType<?>> entityPicker(){
      Picker<EntityType<?>> gui = new Picker<>(player, eggTypes(), color, this::back);
      gui.setTitle(Component.translatable("text.ancestralarchetypes.editor_entity_title"));
      gui.curSort(ArchetypeSelectionGui.Sort.of(List.of(new ArchetypeSelectionGui.Sort.Entry<EntityType<?>>("text.ancestralarchetypes.sort_alphabetical", TextColor.AQUA.getValue(),
            Comparator.comparing(type -> ArchetypeUtils.translatedText(player, type.getDescription()))))));
      Supplier<List<ArchetypeSelectionGui.Filter<EntityType<?>>>> filters = new Supplier<>() {
         @Override
         public List<ArchetypeSelectionGui.Filter<EntityType<?>>> get(){
            List<ArchetypeSelectionGui.Filter<EntityType<?>>> list = new ArrayList<>();
            list.add(new ArchetypeSelectionGui.Filter<>("all", Component.translatable("text.ancestralarchetypes.filter_all"), TextColor.WHITE.getValue(), type -> true, this));
            for(MobCategory category : MobCategory.values()){
               list.add(new ArchetypeSelectionGui.Filter<>(category.getName(), Component.translatable("text.ancestralarchetypes.mob_category." + category.getName()), TextColor.YELLOW.getValue(), type -> type.getCategory() == category, this));
            }
            return list;
         }
      };
      gui.curFilter(filters.get().getFirst());
      gui.itemElemBuilder((type, index) -> {
         GuiElementBuilder element = GuiElementBuilder.from(new ItemStack(egg(type))).hideDefaultTooltip().splitLines(false);
         element.setName(type.getDescription().copy().withColor(color));
         element.addLoreLine(TextUtils.removeItalics(Component.literal(EntityType.getKey(type).toString()).withStyle(ChatFormatting.DARK_GRAY)));
         if(type == entityType){
            element.glow();
            element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_selected").withStyle(ChatFormatting.GOLD)));
         }
         return element;
      });
      gui.elemClickFunction((type, index, clickType) -> gui.pick(() -> set(Step.ENTITY_TYPE, () -> entityType = type)));
      gui.extraButton(50, () -> GuiElementBuilder.from(GraphicalItem.withColor(GraphicalItem.CANCEL_COLOR, color)).hideDefaultTooltip().splitLines(false)
            .setName(Component.translatable("text.ancestralarchetypes.editor_no_entity").withStyle(ChatFormatting.RED))
            .addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_no_entity_info").withStyle(ChatFormatting.GRAY)))
            .addLoreLine(Component.empty())
            .addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_click_select"))
            .glow(entityType == null)
            .setCallback(clickType -> gui.pick(() -> set(Step.ENTITY_TYPE, () -> entityType = null))));
      return gui;
   }

   private Picker<ArchetypeAbility> abilityPicker(){
      Set<ArchetypeAbility> selection = new HashSet<>(abilities);
      List<ArchetypeAbility> all = ArchetypeRegistry.ABILITIES.stream().toList();
      Picker<ArchetypeAbility> gui = new Picker<>(player, all, color, this::back);
      gui.setTitle(Component.translatable("text.ancestralarchetypes.editor_abilities_title"));
      gui.curSort(ArchetypeSelectionGui.Sort.of(List.of(
            new ArchetypeSelectionGui.Sort.Entry<>("text.ancestralarchetypes.sort_alphabetical", TextColor.AQUA.getValue(),
                  Comparator.comparing(ability -> ArchetypeUtils.translatedText(player, ability.getName()))),
            new ArchetypeSelectionGui.Sort.Entry<>("text.ancestralarchetypes.sort_selected", TextColor.GREEN.getValue(),
                  Comparator.<ArchetypeAbility, Boolean>comparing(ability -> !selection.contains(ability)).thenComparing(ability -> ArchetypeUtils.translatedText(player, ability.getName())))
      )));
      Supplier<List<ArchetypeSelectionGui.Filter<ArchetypeAbility>>> filters = new Supplier<>() {
         @Override
         public List<ArchetypeSelectionGui.Filter<ArchetypeAbility>> get(){
            return List.of(
                  new ArchetypeSelectionGui.Filter<>("all", Component.translatable("text.ancestralarchetypes.filter_all"), TextColor.WHITE.getValue(), ability -> true, this),
                  new ArchetypeSelectionGui.Filter<>("selected", Component.translatable("text.ancestralarchetypes.filter_selected"), TextColor.GREEN.getValue(), selection::contains, this),
                  new ArchetypeSelectionGui.Filter<>("unselected", Component.translatable("text.ancestralarchetypes.filter_unselected"), TextColor.RED.getValue(), ability -> !selection.contains(ability), this),
                  new ArchetypeSelectionGui.Filter<>("active", Component.translatable("text.ancestralarchetypes.filter_active"), TextColor.GOLD.getValue(), ArchetypeAbility::active, this),
                  new ArchetypeSelectionGui.Filter<>("passive", Component.translatable("text.ancestralarchetypes.filter_passive"), TextColor.AQUA.getValue(), ability -> !ability.active(), this));
         }
      };
      gui.curFilter(filters.get().getFirst());
      gui.itemElemBuilder((ability, index) -> abilityElement(ability, selection, all));
      gui.elemClickFunction((ability, index, clickType) -> {
         if(!selection.remove(ability)) selection.add(ability);
         gui.buildPage();
      });
      gui.extraButton(50, () -> {
         GuiElementBuilder confirm = GuiElementBuilder.from(GraphicalItem.with(GraphicalItem.CONFIRM)).hideDefaultTooltip().splitLines(false)
               .setName(Component.translatable("text.ancestralarchetypes.editor_abilities_confirm").withStyle(ChatFormatting.GREEN));
         confirm.addLoreLine(Component.empty());
         confirm.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_abilities_list").withStyle(ChatFormatting.DARK_AQUA)));
         if(selection.isEmpty()){
            confirm.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.none").withStyle(ChatFormatting.GRAY)));
         }
         selection.stream().map(ability -> ArchetypeUtils.translatedText(player, ability.getName())).sorted()
               .forEach(abilityName -> confirm.addLoreLine(TextUtils.removeItalics(Component.literal(abilityName).withColor(color))));
         return confirm.setCallback(clickType -> gui.pick(() -> set(Step.ABILITIES, () -> {
            abilities.clear();
            abilities.addAll(selection);
         })));
      });
      return gui;
   }

   private GuiElementBuilder abilityElement(ArchetypeAbility ability, Set<ArchetypeAbility> selection, List<ArchetypeAbility> all){
      boolean selected = selection.contains(ability);
      GuiElementBuilder element = GuiElementBuilder.from(ability.getDisplayItemStack()).hideDefaultTooltip().splitLines(false);
      element.setName(ability.getName().withColor(selected ? color : TextColor.GRAY.getValue()));
      for(MutableComponent line : ability.getDescriptionLines(player)){
         element.addLoreLine(line.withStyle(ChatFormatting.GRAY));
      }
      if(ability.active()){
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_ability_active").withStyle(ChatFormatting.GOLD)));
      }
      for(Component line : ArchetypeUtils.configLines(editingArchetype, ability)){
         element.addLoreLine(TextUtils.removeItalics(line));
      }
      if(ability.overrides().length > 0){
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_ability_overrides",
               joinNames(Arrays.asList(ability.overrides()))).withStyle(ChatFormatting.DARK_AQUA)));
      }
      List<ArchetypeAbility> overriddenBy = all.stream().filter(other -> other.overrides(ability)).toList();
      if(!overriddenBy.isEmpty()){
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_ability_overridden",
               joinNames(overriddenBy)).withStyle(ChatFormatting.DARK_AQUA)));
      }
      element.addLoreLine(Component.empty());
      if(selected){
         element.glow();
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_ability_selected").withStyle(ChatFormatting.GREEN)));
         element.addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_click_remove"));
      }else{
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_ability_unselected").withStyle(ChatFormatting.RED)));
         element.addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_click_add"));
      }
      return element;
   }

   private Component joinNames(List<ArchetypeAbility> list){
      return Component.literal(String.join(", ", list.stream().map(other -> ArchetypeUtils.translatedText(player, other.getName())).toList()));
   }
   
   private static class Picker<T> extends PagedGui<T> {
      private final int color;
      private final Runnable onBack;
      private final Map<Integer, Supplier<GuiElementBuilder>> extraButtons = new HashMap<>();
      private boolean picked = false;

      Picker(ServerPlayer player, List<T> items, int color, Runnable onBack){
         super(MenuType.GENERIC_9x6, player, items);
         this.color = color;
         this.onBack = onBack;
         blankItem(GuiElementBuilder.from(GraphicalItem.withColor(GraphicalItem.PAGE_BG, color)).hideTooltip());
      }

      void extraButton(int slot, Supplier<GuiElementBuilder> button){
         extraButtons.put(slot, button);
      }

      void pick(Runnable action){
         picked = true;
         action.run();
      }

      void show(){
         buildPage();
         open();
      }

      @Override
      public void buildPage(){
         GuiHelper.outlineGUI(this, color, Component.empty());
         if(onBack != null){
            setSlot(48, GuiElementBuilder.from(GraphicalItem.withColor(GraphicalItem.ARROW_LEFT, color)).hideDefaultTooltip().splitLines(false)
                  .setName(Component.translatable("text.ancestralarchetypes.editor_back").withStyle(ChatFormatting.GOLD))
                  .setCallback(clickType -> close()));
         }
         extraButtons.forEach((slot, button) -> setSlot(slot, button.get()));
         super.buildPage();
      }

      @Override
      public void afterRemoval(){
         super.afterRemoval();
         if(!picked && !reOpen && onBack != null) onBack.run();
      }
   }
   
   // The anvil takes at most 50 characters, too few for most of this mod's own keys, so those are shown and typed
   // without the mod id in front
   private static final List<String> SHORT_KEY_ROOTS = List.of("archetype.", "subarchetype.", "ability.");
   
   public static String shortenKey(String key){
      String prefix = MOD_ID + ".";
      return key.startsWith(prefix) && SHORT_KEY_ROOTS.stream().anyMatch(key.substring(prefix.length())::startsWith) ? key.substring(prefix.length()) : key;
   }
   
   public static String expandKey(String input){
      return SHORT_KEY_ROOTS.stream().anyMatch(input::startsWith) ? MOD_ID + "." + input : input;
   }
   
   private static class TextStep extends AnvilInputGui {
      private final ArchetypeEditorGui editor;
      private final Step step;
      private final boolean allowKey;
      private boolean keyMode;
      private boolean done = false;

      TextStep(ArchetypeEditorGui editor, Step step, Component current){
         this(editor, step, current.getContents() instanceof TranslatableContents contents ? shortenKey(contents.getKey()) : current.getString(), true);
         this.keyMode = current.getContents() instanceof TranslatableContents;
         update();
      }

      TextStep(ArchetypeEditorGui editor, Step step, String current, boolean allowKey){
         super(editor.getPlayer(), false);
         this.editor = editor;
         this.step = step;
         this.allowKey = allowKey;
         setTitle(Component.translatable("text.ancestralarchetypes.editor_enter_" + step.name().toLowerCase(Locale.ROOT)));
         setDefaultInputValue(current);
         update();
      }

      @Override
      public void onInput(String input){
         update();
      }

      private void update(){
         if(allowKey){
            setSlot(1, GuiElementBuilder.from(new ItemStack(keyMode ? Items.WRITABLE_BOOK : Items.PAPER)).hideDefaultTooltip().splitLines(false)
                  .setName(Component.translatable(keyMode ? "text.ancestralarchetypes.editor_mode_key" : "text.ancestralarchetypes.editor_mode_literal").withStyle(ChatFormatting.AQUA))
                  .addLoreLine(TextUtils.removeItalics(Component.translatable(keyMode ? "text.ancestralarchetypes.editor_mode_key_info" : "text.ancestralarchetypes.editor_mode_literal_info").withStyle(ChatFormatting.GRAY)))
                  .addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_mode_toggle"))
                  .setCallback(clickType -> {
                     keyMode = !keyMode;
                     update();
                  }));
         }else{
            setSlot(1, GuiElementBuilder.from(GraphicalItem.withColor(GraphicalItem.PAGE_BG, editor.color)).hideTooltip());
         }

         String input = getInput() == null ? "" : getInput().trim();
         String problem = switch(step){
            case ID -> editor.idProblem(input);
            case NAME -> input.isEmpty() ? "text.ancestralarchetypes.editor_need_name" : null;
            default -> null;
         };
         if(problem != null){
            setSlot(2, GuiElementBuilder.from(new ItemStack(Items.BARRIER)).hideDefaultTooltip().splitLines(false)
                  .setName(Component.translatable(problem, input).withStyle(ChatFormatting.RED)));
            return;
         }
         Component result = result(input);
         GuiElementBuilder output = GuiElementBuilder.from(new ItemStack(Items.NAME_TAG)).hideDefaultTooltip().splitLines(false);
         output.setName(step == Step.ID ? Component.literal(input).withStyle(ChatFormatting.WHITE)
               : result.getString().isEmpty() ? Component.translatable("text.ancestralarchetypes.none").withStyle(ChatFormatting.GRAY) : result.copy().withColor(editor.color));
         if(keyMode && !input.isEmpty()){
            output.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_key_preview", expandKey(input)).withStyle(ChatFormatting.DARK_GRAY)));
         }
         output.addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_click_confirm"));
         output.setCallback(clickType -> confirm(input));
         setSlot(2, output);
      }

      private Component result(String input){
         if(input.isEmpty()) return Component.empty();
         return keyMode ? Component.translatable(expandKey(input)) : Component.literal(input);
      }

      private void confirm(String input){
         done = true;
         switch(step){
            case ID -> editor.set(step, () -> editor.id = input);
            case NAME -> editor.set(step, () -> editor.name = result(input));
            case DESCRIPTION -> editor.set(step, () -> editor.description = result(input));
         }
      }

      @Override
      public void afterRemoval(){
         super.afterRemoval();
         if(!done && !reOpen) editor.back();
      }
   }

   private static class ColorStep extends SimpleGui {
      private final ArchetypeEditorGui editor;
      private boolean done = false;

      ColorStep(ArchetypeEditorGui editor){
         super(MenuType.GENERIC_9x3, editor.getPlayer(), false);
         this.editor = editor;
         setTitle(Component.translatable("text.ancestralarchetypes.editor_color_title"));
      }

      void show(){
         DyeColor[] dyes = DyeColor.values();
         for(int i = 0; i < dyes.length; i++){
            DyeColor dye = dyes[i];
            int dyeColor = DYE_TEXT_COLORS.pick(dye);
            setSlot(i < 8 ? i : i + 1, GuiElementBuilder.from(new ItemStack(Items.DYE.pick(dye))).hideDefaultTooltip().splitLines(false)
                  .setName(Component.literal(String.format("#%06X", dyeColor)).withColor(dyeColor))
                  .addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_click_confirm"))
                  .setCallback(clickType -> pick(dyeColor)));
         }
         setSlot(8, GuiElementBuilder.from(new ItemStack(Items.DYE.pick(closestDye(editor.color)))).hideDefaultTooltip().splitLines(false).glow()
               .setName(Component.translatable("text.ancestralarchetypes.editor_color_current", Component.literal(String.format("#%06X", editor.color)).withColor(editor.color)).withStyle(ChatFormatting.WHITE))
               .addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_color_keep"))
               .setCallback(clickType -> pick(editor.color)));
         setSlot(17, GuiElementBuilder.from(new ItemStack(Items.NAME_TAG)).hideDefaultTooltip().splitLines(false)
               .setName(Component.translatable("text.ancestralarchetypes.editor_color_custom").withStyle(ChatFormatting.AQUA))
               .addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_color_custom_info").withStyle(ChatFormatting.GRAY)))
               .addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_click_enter"))
               .setCallback(clickType -> {
                  done = true;
                  new HexStep(editor).open();
               }));
         for(int i = 18; i < 27; i++){
            setSlot(i, GuiElementBuilder.from(GraphicalItem.withColor(GraphicalItem.PAGE_BG, editor.color)).hideTooltip());
         }
         setSlot(18, GuiElementBuilder.from(GraphicalItem.with(GraphicalItem.LEFT_ARROW)).hideDefaultTooltip().splitLines(false)
               .setName(Component.translatable("text.ancestralarchetypes.editor_back").withStyle(ChatFormatting.GOLD))
               .setCallback(clickType -> close()));
         open();
      }

      private void pick(int color){
         done = true;
         editor.set(Step.COLOR, () -> editor.color = color);
      }

      @Override
      public void afterRemoval(){
         super.afterRemoval();
         if(!done && !reOpen) editor.back();
      }
   }

   private static class HexStep extends AnvilInputGui {
      private final ArchetypeEditorGui editor;
      private boolean done = false;

      HexStep(ArchetypeEditorGui editor){
         super(editor.getPlayer(), false);
         this.editor = editor;
         setTitle(Component.translatable("text.ancestralarchetypes.editor_color_custom"));
         setDefaultInputValue(String.format("#%06X", editor.color));
         setSlot(1, GuiElementBuilder.from(GraphicalItem.withColor(GraphicalItem.PAGE_BG, editor.color)).hideTooltip());
         onInput(getInput());
      }

      @Override
      public void onInput(String input){
         String trimmed = input == null ? "" : input.trim();
         Optional<TextColor> parsed = TextColor.parseColor((trimmed.matches("[0-9a-fA-F]{6}") ? "#" + trimmed : trimmed).toLowerCase(Locale.ROOT)).result();
         if(parsed.isEmpty()){
            setSlot(2, GuiElementBuilder.from(new ItemStack(Items.BARRIER)).hideDefaultTooltip().splitLines(false)
                  .setName(Component.translatable("command.ancestralarchetypes.invalid_color", trimmed).withStyle(ChatFormatting.RED)));
            return;
         }
         int value = parsed.get().getValue();
         setSlot(2, GuiElementBuilder.from(new ItemStack(Items.DYE.pick(closestDye(value)))).hideDefaultTooltip().splitLines(false)
               .setName(Component.literal(String.format("#%06X", value)).withColor(value))
               .addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_click_confirm"))
               .setCallback(clickType -> {
                  done = true;
                  editor.set(Step.COLOR, () -> editor.color = value);
               }));
      }

      @Override
      public void afterRemoval(){
         super.afterRemoval();
         if(!done && !reOpen) editor.back();
      }
   }
   
   private static class ItemStep extends SimpleGui {
      private final ArchetypeEditorGui editor;
      private boolean done = false;
      private ItemStackTemplate clicked;

      ItemStep(ArchetypeEditorGui editor){
         super(MenuType.GENERIC_9x3, editor.getPlayer(), false);
         this.editor = editor;
         setTitle(Component.translatable("text.ancestralarchetypes.editor_item_title"));
      }

      void show(){
         GuiHelper.outlineGUI(this, editor.color, Component.empty());
         setSlot(13, GuiElementBuilder.from(editor.item.create()).hideDefaultTooltip().splitLines(false)
               .setName(Component.translatable("text.ancestralarchetypes.editor_item_current", editor.item.create().getHoverName()).withColor(editor.color))
               .addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.editor_item_info").withStyle(ChatFormatting.GRAY)))
               .addLoreLine(ArchetypeUtils.clickLine("text.ancestralarchetypes.editor_item_keep"))
               .setCallback(clickType -> pick(editor.item)));
         setSlot(18, GuiElementBuilder.from(GraphicalItem.with(GraphicalItem.LEFT_ARROW)).hideDefaultTooltip().splitLines(false)
               .setName(Component.translatable("text.ancestralarchetypes.editor_back").withStyle(ChatFormatting.GOLD))
               .setCallback(clickType -> close()));
         open();
      }

      @Override
      public boolean onAnyClick(int index, ClickType type, ContainerInput action){
         if(index < getSize()) return true;
         Slot slot = getSlotRedirectOrPlayer(index);
         ItemStack stack = slot != null ? slot.getItem() : ItemStack.EMPTY;
         if(!stack.isEmpty()) clicked = ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1));
         return false;
      }
      
      @Override
      public void onTick(){
         super.onTick();
         if(clicked != null && !done) pick(clicked);
      }

      private void pick(ItemStackTemplate item){
         done = true;
         editor.set(Step.ITEM, () -> editor.item = item);
      }

      @Override
      public void afterRemoval(){
         super.afterRemoval();
         if(!done && !reOpen) editor.back();
      }
   }
   
   private enum Step { ID, NAME, DESCRIPTION, COLOR, ITEM, CLASS, ENTITY_TYPE, ABILITIES }
}

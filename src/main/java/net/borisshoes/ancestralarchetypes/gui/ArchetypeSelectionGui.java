package net.borisshoes.ancestralarchetypes.gui;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.borisshoes.ancestralarchetypes.*;
import net.borisshoes.ancestralarchetypes.misc.ArchetypeUtils;
import net.borisshoes.borislib.gui.*;
import net.borisshoes.borislib.utils.TextUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.*;

public class ArchetypeSelectionGui extends PagedGui<SubArchetype> {

   public static final int COLOR = 0x20c3e0;
   private static final int DISABLED_COLOR = 0x777777;

   private final boolean showOnly;
   private final Consumer<SubArchetype> picker;
   private final boolean admin;

   public ArchetypeSelectionGui(ServerPlayer player, boolean showOnly){
      this(player, showOnly, null);
   }
   
   public ArchetypeSelectionGui(ServerPlayer player, boolean showOnly, Consumer<SubArchetype> picker){
      super(MenuType.GENERIC_9x6, player, new ArrayList<>());
      this.showOnly = showOnly;
      this.picker = picker;
      this.admin = picker != null || player.checkPermission(Identifier.fromNamespaceAndPath(MOD_ID, "enablearchetype"), PermissionLevel.GAMEMASTERS);
      setTitle(Component.translatable(picker != null ? "text.ancestralarchetypes.gui_title_edit" : "text.ancestralarchetypes.gui_title"));
      blankItem(GuiElementBuilder.from(GraphicalItem.withColor(GraphicalItem.PAGE_BG, COLOR)).hideTooltip());

      Function<SubArchetype, String> name = sub -> ArchetypeUtils.translatedText(player, sub.getName()).toLowerCase(Locale.ROOT);
      Comparator<SubArchetype> byName = Comparator.comparing(name).thenComparing(SubArchetype::getId);
      curSort(Sort.of(List.of(
            new Sort.Entry<>("text.ancestralarchetypes.sort_class", TextColor.GREEN.getValue(),
                  Comparator.comparing(SubArchetype::getArchetype, Comparator.nullsLast(classOrder(player))).thenComparing(byName)),
            new Sort.Entry<>("text.ancestralarchetypes.sort_alphabetical", TextColor.AQUA.getValue(), byName)
      )));
      curFilter(archetypeFilters(player).get().getFirst());
      elemClickFunction(this::clickArchetype);
      itemElemBuilder((sub, index) -> archetypeElement(sub));
   }

   public static Comparator<Archetype> classOrder(ServerPlayer player){
      return Comparator.<Archetype, String>comparing(archetype -> ArchetypeUtils.translatedText(player, archetype.getName()).toLowerCase(Locale.ROOT)).thenComparing(Archetype::id);
   }
   
   private static Supplier<List<Filter<SubArchetype>>> archetypeFilters(ServerPlayer player){
      return new Supplier<>() {
         @Override
         public List<Filter<SubArchetype>> get(){
            List<Filter<SubArchetype>> filters = new ArrayList<>();
            filters.add(new Filter<>("all", Component.translatable("text.ancestralarchetypes.filter_all"), TextColor.WHITE.getValue(), sub -> true, this));
            filters.add(new Filter<>("built_in", Component.translatable("text.ancestralarchetypes.filter_built_in"), TextColor.GOLD.getValue(), SubArchetype::isBuiltIn, this));
            filters.add(new Filter<>("custom", Component.translatable("text.ancestralarchetypes.filter_custom"), TextColor.LIGHT_PURPLE.getValue(), sub -> !sub.isBuiltIn(), this));
            for(Archetype archetype : ArchetypeLookup.archetypes().stream().sorted(classOrder(player)).toList()){
               filters.add(new Filter<>("class:" + archetype.id(), archetype.getName(), archetype.color(), sub -> Objects.equals(sub.getArchetype(), archetype), this));
            }
            return filters;
         }
      };
   }

   @Override
   public void buildPage(){
      items(ArchetypeLookup.subArchetypes().stream().filter(sub -> admin || sub.isSelectable()).toList());
      GuiHelper.outlineGUI(this, COLOR, Component.empty());
      setSlot(4, headerElement());
      super.buildPage();
   }

   private GuiElementBuilder headerElement(){
      PlayerArchetypeData profile = profile(player);
      GuiElementBuilder head = new GuiElementBuilder(Items.PLAYER_HEAD).setProfile(player.getGameProfile());
      head.setComponent(DataComponents.TOOLTIP_DISPLAY, GraphicalItem.NO_SPLIT_TOOLTIP);
      head.setName(getTitle().copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
      head.addLoreLine(TextUtils.removeItalics(Component.translatable(picker != null ? "text.ancestralarchetypes.gui_subtitle_edit" : "text.ancestralarchetypes.gui_subtitle_1").withStyle(ChatFormatting.DARK_AQUA)));
      SubArchetype current = profile.getSubArchetype();
      if(current != null && picker == null){
         head.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.gui_current", current.getName().withColor(current.getColor())).withStyle(ChatFormatting.AQUA)));
         if(!showOnly){
            head.addLoreLine(Component.empty());
            head.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.gui_subtitle_2").withStyle(ChatFormatting.RED)));
            head.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.warning").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC)));
            head.setCallback(clickType -> {
               profile.changeArchetype(player, null, false);
               if(CONFIG.getBoolean(ArchetypeRegistry.LOG_COMMAND_USAGE)){
                  log(0, Component.translatable("text.ancestralarchetypes.changed_archetype", player.getPlainTextName(), Component.translatable("text.ancestralarchetypes.none")).getString());
               }
               close();
            });
         }
      }
      return head;
   }

   private GuiElementBuilder archetypeElement(SubArchetype sub){
      boolean enabled = sub.isSelectable();
      int color = enabled ? sub.getColor() : DISABLED_COLOR;
      GuiElementBuilder element = GuiElementBuilder.from(sub.getDisplayItem().create()).hideDefaultTooltip().splitLines(false);
      element.setName(sub.getName().withColor(color).withStyle(ChatFormatting.BOLD));
      Archetype archetype = sub.getArchetype();
      if(archetype != null){
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.gui_class", archetype.getName()).withColor(archetype.color())));
      }
      for(MutableComponent line : sub.getDescriptionLines(player)){
         element.addLoreLine(line.withColor(TextUtils.getClosestFormatting(color)));
      }
      element.addLoreLine(Component.empty());
      if(!sub.isEnabled()){
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.gui_disabled").withStyle(ChatFormatting.RED)));
      }else if(archetype == null){
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.gui_no_class").withStyle(ChatFormatting.RED)));
      }
      if(sub.equals(profile(player).getSubArchetype())){
         element.glow();
         element.addLoreLine(TextUtils.removeItalics(Component.translatable("text.ancestralarchetypes.gui_is_current").withStyle(ChatFormatting.GOLD)));
      }
      element.addLoreLine(ArchetypeUtils.clickLine(picker != null ? "text.ancestralarchetypes.gui_click_edit" : "text.ancestralarchetypes.gui_click_view"));
      return element;
   }

   private void clickArchetype(SubArchetype sub, int index, ClickType clickType){
      if(picker != null){
         picker.accept(sub);
      }else{
         new DetailGui(this, sub).open();
      }
   }

   public void show(){
      buildPage();
      open();
   }
   
   public static class DetailGui extends SimpleGui {
      private static final int[][] DYNAMIC_SLOTS = {{}, {3}, {1, 5}, {1, 3, 5}, {0, 2, 4, 6}, {1, 2, 3, 4, 5}, {0, 1, 2, 4, 5, 6}, {0, 1, 2, 3, 4, 5, 6}};
      public static final int ABILITIES_PER_PAGE = 28;
      private final ArchetypeSelectionGui parent;
      private final SubArchetype subArchetype;
      private final List<ArchetypeAbility> abilities;
      private int abilityPage;
      private boolean returnOnClose = true;

      public DetailGui(ArchetypeSelectionGui parent, SubArchetype subArchetype){
         super(screenType(subArchetype), parent.getPlayer(), false);
         this.parent = parent;
         this.subArchetype = subArchetype;
         this.abilities = new ArrayList<>(subArchetype.getActualAbilities());
         this.abilities.sort(Comparator.comparing(ability -> ArchetypeUtils.translatedText(player, ability.getName())));
         setTitle(subArchetype.getName());
         build();
      }
      
      public int abilityPages(){
         return Math.max(1, (int) Math.ceil(abilities.size() / (double) ABILITIES_PER_PAGE));
      }
      
      public int abilityPage(){
         return abilityPage;
      }
      
      public void showAbilityPage(int page){
         this.abilityPage = Math.clamp(page, 0, abilityPages() - 1);
         build();
      }

      private static MenuType<?> screenType(SubArchetype sub){
         int rows = Math.max(1, (int) Math.ceil(sub.getActualAbilities().size() / 7.0));
         return switch(rows){
            case 1 -> MenuType.GENERIC_9x3;
            case 2 -> MenuType.GENERIC_9x4;
            case 3 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
         };
      }

      private void build(){
         int color = subArchetype.getColor();
         // Cleared first, as a page with fewer abilities would leave the last page's behind
         for(int row = 1; row <= 4 && row * 9 < getSize() - 9; row++){
            for(int column = 1; column <= 7; column++) clearSlot(row * 9 + column);
         }
         GuiHelper.outlineGUI(this, color, Component.empty());

         GuiElementBuilder subArchetypeItem = GuiElementBuilder.from(subArchetype.getDisplayItem().create()).hideDefaultTooltip().splitLines(false);
         subArchetypeItem.setName(subArchetype.getName().withColor(color).withStyle(ChatFormatting.BOLD));
         for(MutableComponent line : subArchetype.getDescriptionLines(player)){
            subArchetypeItem.addLoreLine(line.withColor(TextUtils.getClosestFormatting(color)));
         }
         subArchetypeItem.setCallback(clickType -> close());
         setSlot(4, subArchetypeItem);

         // Abilities past the first 28 go on further pages
         List<ArchetypeAbility> shown = abilities.subList(abilityPage * ABILITIES_PER_PAGE, Math.min(abilities.size(), (abilityPage + 1) * ABILITIES_PER_PAGE));
         int rows = (int) Math.ceil(shown.size() / 7.0);
         for(int i = 0; i < rows; i++){
            int[] dynamicSlot = DYNAMIC_SLOTS[Math.min(7, shown.size() - 7 * i)];
            for(int j = 0; j < dynamicSlot.length; j++){
               ArchetypeAbility ability = shown.get(i * 7 + j);
               GuiElementBuilder abilityItem = GuiElementBuilder.from(ability.getDisplayItemStack()).hideDefaultTooltip().splitLines(false);
               abilityItem.setName(ability.getName().withColor(color).withStyle(ChatFormatting.BOLD));
               for(MutableComponent line : ability.getDescriptionLines(player)){
                  abilityItem.addLoreLine(line.withColor(TextUtils.getClosestFormatting(color)));
               }
               for(Component line : ArchetypeUtils.configLines(subArchetype, ability)){
                  abilityItem.addLoreLine(TextUtils.removeItalics(line));
               }
               setSlot((i + 1) * 9 + 1 + dynamicSlot[j], abilityItem);
            }
         }

         PlayerArchetypeData profile = profile(player);
         if(!parent.showOnly && subArchetype.isSelectable() && profile.getSubArchetype() != subArchetype){
            setSlot(getSize() - 5, GuiElementBuilder.from(GraphicalItem.with(GraphicalItem.CONFIRM)).hideDefaultTooltip().splitLines(false)
                  .setName(Component.translatable("text.ancestralarchetypes.confirm_selection").withStyle(ChatFormatting.GREEN))
                  .addLoreLine(Component.translatable("text.ancestralarchetypes.warning").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC))
                  .setCallback(clickType -> choose()));
         }

         setSlot(getSize() - 9, GuiElementBuilder.from(GraphicalItem.withColor(GraphicalItem.ARROW_LEFT, color)).hideDefaultTooltip().splitLines(false)
               .setName(Component.translatable("text.ancestralarchetypes.return").withStyle(ChatFormatting.GOLD))
               .setCallback(clickType -> close()));

         int pages = abilityPages();
         if(pages > 1){
            setSlot(getSize() - 7, GuiElementBuilder.from(GraphicalItem.with(GraphicalItem.LEFT_ARROW)).hideDefaultTooltip().splitLines(false)
                  .setName(Component.translatable("gui.borislib.prev_page_title", Math.max(1, abilityPage), pages).withStyle(ChatFormatting.GOLD))
                  .setCallback(clickType -> showAbilityPage(abilityPage - 1)));
            setSlot(getSize() - 3, GuiElementBuilder.from(GraphicalItem.with(GraphicalItem.RIGHT_ARROW)).hideDefaultTooltip().splitLines(false)
                  .setName(Component.translatable("gui.borislib.next_page_title", Math.min(pages, abilityPage + 2), pages).withStyle(ChatFormatting.GOLD))
                  .setCallback(clickType -> showAbilityPage(abilityPage + 1)));
         }
      }

      private void choose(){
         if(!subArchetype.isSelectable() || ArchetypeLookup.getSubArchetype(subArchetype.getId()) != subArchetype) return;
         profile(player).changeArchetype(player, subArchetype, false);
         if(CONFIG.getBoolean(ArchetypeRegistry.LOG_COMMAND_USAGE)){
            log(0, Component.translatable("text.ancestralarchetypes.changed_archetype", player.getPlainTextName(), subArchetype.getName()).getString());
         }
         returnOnClose = false;
         close();
      }

      @Override
      public void afterRemoval(){
         super.afterRemoval();
         if(returnOnClose && !reOpen) parent.show();
      }
   }
   
   public static class Filter<A> extends GuiFilter<A> {
      private final String id;
      private final Component label;
      private final Supplier<List<Filter<A>>> list;

      public Filter(String id, Component label, int color, Predicate<A> predicate, Supplier<List<Filter<A>>> list){
         super(id, color, predicate);
         this.id = id;
         this.label = label;
         this.list = list;
      }

      @Override
      public Component getColoredLabel(){
         return label.copy().withColor(getColor());
      }

      @Override
      protected List<Filter<A>> getList(){
         return list.get();
      }

      @Override
      @SuppressWarnings("unchecked")
      protected <T extends GuiFilterSort<A>> T getStaticDefault(){
         return (T) list.get().getFirst();
      }

      @Override
      public boolean equals(Object o){
         return o instanceof Filter<?> other && id.equals(other.id);
      }

      @Override
      public int hashCode(){
         return id.hashCode();
      }
   }

   public static class Sort<A> extends GuiSort<A> {
      private List<Sort<A>> list;

      private Sort(String key, int color, Comparator<A> comparator){
         super(key, color, comparator);
      }

      public record Entry<A>(String key, int color, Comparator<A> comparator) {}
      
      public static <A> Sort<A> of(List<Entry<A>> entries){
         List<Sort<A>> sorts = new ArrayList<>();
         for(Entry<A> entry : entries){
            sorts.add(new Sort<>(entry.key(), entry.color(), entry.comparator()));
         }
         sorts.forEach(sort -> sort.list = sorts);
         return sorts.getFirst();
      }

      @Override
      protected List<Sort<A>> getList(){
         return list;
      }

      @Override
      @SuppressWarnings("unchecked")
      protected <T extends GuiFilterSort<A>> T getStaticDefault(){
         return (T) list.getFirst();
      }
   }
}

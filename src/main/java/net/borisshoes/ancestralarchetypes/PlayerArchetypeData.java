package net.borisshoes.ancestralarchetypes;

import com.mojang.datafixers.util.Pair;
import io.github.ladysnake.pal.VanillaAbilities;
import net.borisshoes.ancestralarchetypes.callbacks.MetamorphTNTShieldCallback;
import net.borisshoes.ancestralarchetypes.entities.CreakingHeartEntity;
import net.borisshoes.ancestralarchetypes.items.AbilityItem;
import net.borisshoes.ancestralarchetypes.misc.ArchetypeUtils;
import net.borisshoes.ancestralarchetypes.misc.EcholocationVibrationSystem;
import net.borisshoes.ancestralarchetypes.misc.MetamorphTypes;
import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.datastorage.DataKey;
import net.borisshoes.borislib.datastorage.DataRegistry;
import net.borisshoes.borislib.datastorage.StorableData;
import net.borisshoes.borislib.utils.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.AtlasIds;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.animal.equine.Variant;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.*;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.*;
import static net.borisshoes.ancestralarchetypes.ArchetypeRegistry.ITEMS;
import static net.borisshoes.ancestralarchetypes.ArchetypeRegistry.SLOW_HOVER_ABILITY;
import static net.borisshoes.ancestralarchetypes.items.MetamorphHeadItem.METAMORPH_HIDDEN_MODEL;
import static net.borisshoes.ancestralarchetypes.items.MetamorphHeadItem.METAMORPH_VISIBLE_MODEL;

public class PlayerArchetypeData implements StorableData {
   
   public static final DataKey<PlayerArchetypeData> KEY = DataRegistry.register(DataKey.ofPlayer(archetypesId("playerdata"), PlayerArchetypeData::new));
   
   private static final double OXIDATION_HEALTH_STEP = 0.1;
   private static final int OXIDATION_BAR_STEPS = 200;
   private static final int MINI_BAR_LENGTH = 10;
   private static final AtlasSprite[] OXIDATION_SPRITES = {
         new AtlasSprite(AtlasIds.BLOCKS, Identifier.withDefaultNamespace("block/copper_block")),
         new AtlasSprite(AtlasIds.BLOCKS, Identifier.withDefaultNamespace("block/exposed_copper")),
         new AtlasSprite(AtlasIds.BLOCKS, Identifier.withDefaultNamespace("block/weathered_copper")),
         new AtlasSprite(AtlasIds.BLOCKS, Identifier.withDefaultNamespace("block/oxidized_copper"))
   };
   private static final BossEvent.BossBarColor[] OXIDATION_BAR_COLORS = {
         BossEvent.BossBarColor.RED, BossEvent.BossBarColor.RED, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarColor.GREEN
   };

   private final UUID playerID;
   private String username = "";
   private boolean giveReminders = CONFIG.getBoolean(ArchetypeRegistry.REMINDERS_ON_BY_DEFAULT);
   private boolean gliderActive;
   private boolean hoverActive;
   private boolean fortifyActive;
   private int deathReductionSizeLevel;
   private float glideTime;
   private float hoverTime;
   private float fortifyTime;
   private int metamorphTime;
   private int metamorphFuseTime;
   private boolean metamorphTntShield;
   private float savedFlySpeed = 0.05f;
   private int leapCooldown;
   private int leapCharge;
   private int gliderColor = 0xFFFFFF;
   private int helmetColor = 0xA06540;
   private long ticksSinceArchetypeChange = CONFIG.getInt(ArchetypeRegistry.ARCHETYPE_CHANGE_COOLDOWN);
   private Holder<TrimMaterial> gliderTrimMaterial;
   private Holder<TrimMaterial> helmetTrimMaterial;
   private int archetypeChangesAllowed = CONFIG.getInt(ArchetypeRegistry.STARTING_ARCHETYPE_CHANGES);
   private int giveItemsCooldown;
   private int oxidationTicks;
   private int oxidationPauseTicks;
   private int oxidationBoostTicks;
   private double oxidationBoostMultiplier = 1.0;
   private double oxidationRemainder;
   private int oxidationPauseDuration;
   private int oxidationBoostDuration;
   private boolean showOxidationBar = true;
   private ServerBossEvent oxidationBar;
   private int meowCooldown;
   private UUID lastStormBolt;
   private int windriderAirTicks;
   private int tooltipSignature;
   private float healthUpdate;
   private MetamorphTypes activeMetamorph;
   private EcholocationVibrationSystem vibrationSystem;
   private CreakingHeartEntity creakingHeart;
   private long creakingRespawnDeathTick = 0L;
   private int creakingRespawnGraceTicks = 0;
   private ItemStack potionBrewerStack = ItemStack.EMPTY;
   private Markings horseMarking = Markings.NONE;
   private Variant horseColor = Variant.CHESTNUT;
   private String mountName = null;
   // The saved archetype id is kept even when it can't be resolved (e.g. a custom archetype that failed to load),
   // and the resolved archetype is cached until the lookup changes
   private String subArchetypeId = "";
   private SubArchetype subArchetype;
   private int resolvedGeneration = -1;
   // Replaced, never mutated, so threads reading it (Polymer's item context check) always see a complete set
   private volatile Set<ArchetypeAbility> abilities = Set.of();
   private final HashMap<ArchetypeAbility, CooldownEntry> abilityCooldowns = new HashMap<>();
   private final HashMap<ArchetypeAbility, Pair<UUID, Float>> mountData = new HashMap<>();
   private final SimpleContainer mountInventory = new SimpleContainer(54);
   private final SimpleContainer backpackInventory = new SimpleContainer(18);
   
   public PlayerArchetypeData(UUID playerID){
      this.playerID = playerID;
   }
   
   /**
    * Converts an ItemStack to SNBT string using the server's registry access
    */
   private static String itemStackToSnbt(ItemStack stack){
      if(stack.isEmpty() || BorisLib.SERVER == null) return "";
      try{
         RegistryOps<Tag> ops = BorisLib.SERVER.registryAccess().createSerializationContext(NbtOps.INSTANCE);
         Tag tag = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
         return tag.toString();
      }catch(Exception e){
         AncestralArchetypes.LOGGER.warn("Failed to serialize ItemStack to SNBT: {}", e.getMessage());
         return "";
      }
   }
   
   /**
    * Parses an ItemStack from SNBT string using the server's registry access
    */
   private static ItemStack itemStackFromSnbt(String snbt){
      if(snbt == null || snbt.isEmpty() || BorisLib.SERVER == null) return ItemStack.EMPTY;
      try{
         CompoundTag tag = TagParser.parseCompoundFully(snbt);
         RegistryOps<Tag> ops = BorisLib.SERVER.registryAccess().createSerializationContext(NbtOps.INSTANCE);
         return ItemStack.CODEC.decode(ops, tag).getOrThrow().getFirst();
      }catch(Exception e){
         AncestralArchetypes.LOGGER.warn("Failed to parse ItemStack from SNBT '{}': {}", snbt, e.getMessage());
         return ItemStack.EMPTY;
      }
   }
   
   @Override
   public void read(ValueInput view){
      this.username = view.getStringOr("username", "");
      this.giveReminders = view.getBooleanOr("giveReminders", CONFIG.getBoolean(ArchetypeRegistry.REMINDERS_ON_BY_DEFAULT));
      this.gliderActive = view.getBooleanOr("gliderActive", false);
      this.hoverActive = view.getBooleanOr("hoverActive", false);
      this.fortifyActive = view.getBooleanOr("fortifyActive", false);
      this.deathReductionSizeLevel = view.getIntOr("deathReductionSizeLevel", 0);
      this.glideTime = view.getFloatOr("glideTime", 0f);
      this.hoverTime = view.getFloatOr("hoverTime", 0f);
      this.fortifyTime = view.getFloatOr("fortifyTime", 0f);
      this.savedFlySpeed = view.getFloatOr("savedFlySpeed", 0.05f);
      this.leapCooldown = view.getIntOr("leapCooldown", 0);
      this.leapCharge = view.getIntOr("leapCharge", 0);
      this.gliderColor = view.getIntOr("gliderColor", 0xFFFFFF);
      this.helmetColor = view.getIntOr("helmetColor", 0xA06540);
      this.archetypeChangesAllowed = view.getIntOr("archetypeChangesAllowed", CONFIG.getInt(ArchetypeRegistry.STARTING_ARCHETYPE_CHANGES));
      this.giveItemsCooldown = view.getIntOr("giveItemsCooldown", 0);
      this.oxidationTicks = Math.max(0, view.getIntOr("oxidationTicks", 0));
      this.oxidationPauseTicks = Math.max(0, view.getIntOr("oxidationPauseTicks", 0));
      this.oxidationBoostTicks = Math.max(0, view.getIntOr("oxidationBoostTicks", 0));
      this.oxidationBoostMultiplier = Math.max(1.0, view.getDoubleOr("oxidationBoostMultiplier", 1.0));
      this.oxidationPauseDuration = Math.max(0, view.getIntOr("oxidationPauseDuration", 0));
      this.oxidationBoostDuration = Math.max(0, view.getIntOr("oxidationBoostDuration", 0));
      this.showOxidationBar = view.getBooleanOr("showOxidationBar", true);
      this.healthUpdate = view.getFloatOr("loginHealth", 20f);
      this.horseMarking = Markings.byId(view.getIntOr("horseMarking", 0));
      this.horseColor = Variant.byId(view.getIntOr("horseColor", 0));
      this.mountName = view.getStringOr("mountName", "");
      if(this.mountName.isEmpty()) this.mountName = null;
      this.ticksSinceArchetypeChange = view.getLongOr("ticksSinceArchetypeChange", CONFIG.getInt(ArchetypeRegistry.ARCHETYPE_CHANGE_COOLDOWN));
      this.metamorphTime = view.getIntOr("metamorphTime", 0);
      this.metamorphFuseTime = view.getIntOr("metamorphFuseTime", 0);
      this.metamorphTntShield = view.getBooleanOr("metamorphTntShield", false);
      this.activeMetamorph = MetamorphTypes.fromString(view.getStringOr("activeMetamorph", ""));
      this.creakingRespawnDeathTick = view.getLongOr("creakingRespawnDeathTick", 0L);
      // Resolve trim materials from registry
      try{
         String gliderTrimStr = view.getStringOr("gliderTrimMaterial", "");
         if(BorisLib.SERVER != null && !gliderTrimStr.isEmpty()){
            this.gliderTrimMaterial = BorisLib.SERVER.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL)
                  .get(Identifier.parse(gliderTrimStr)).orElse(null);
         }
      }catch(Exception e){
         AncestralArchetypes.LOGGER.warn("Failed to resolve glider trim material: {}", e.getMessage());
         this.gliderTrimMaterial = null;
      }
      
      try{
         String helmetTrimStr = view.getStringOr("helmetTrimMaterial", "");
         if(BorisLib.SERVER != null && !helmetTrimStr.isEmpty()){
            this.helmetTrimMaterial = BorisLib.SERVER.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL)
                  .get(Identifier.parse(helmetTrimStr)).orElse(null);
         }
      }catch(Exception e){
         AncestralArchetypes.LOGGER.warn("Failed to resolve helmet trim material: {}", e.getMessage());
         this.helmetTrimMaterial = null;
      }
      
      // Resolved lazily, since custom archetypes may not be loaded yet when player data is read
      this.subArchetypeId = view.getStringOr("subArchetype", "");
      this.subArchetype = null;
      this.resolvedGeneration = -1;
      
      // Parse cooldowns
      abilityCooldowns.clear();
      CompoundTag cooldownTag = view.read("cooldowns", CompoundTag.CODEC).orElse(new CompoundTag());
      for(String key : cooldownTag.keySet()){
         try{
            CompoundTag compound = cooldownTag.getCompound(key).orElse(new CompoundTag());
            ArchetypeAbility ability = ArchetypeRegistry.ABILITIES.getValue(archetypesId(key));
            if(ability != null){
               abilityCooldowns.put(ability, new CooldownEntry(compound.getIntOr("cooldown", 0), compound.getIntOr("duration", 0)));
            }
         }catch(Exception e){
            AncestralArchetypes.LOGGER.warn("Failed to parse cooldown for ability '{}': {}", key, e.getMessage());
         }
      }
      
      // Parse potion brewer stack from SNBT string
      String potionSnbt = view.getStringOr("potionBrewerStack", "");
      this.potionBrewerStack = itemStackFromSnbt(potionSnbt);
      
      // Parse mount data
      this.mountData.clear();
      CompoundTag mountDataTag = view.read("mountData", CompoundTag.CODEC).orElse(new CompoundTag());
      for(String key : mountDataTag.keySet()){
         try{
            ArchetypeAbility ability = ArchetypeRegistry.ABILITIES.getValue(archetypesId(key));
            if(ability != null){
               CompoundTag entryTag = mountDataTag.getCompound(key).orElse(new CompoundTag());
               UUID uuid = AlgoUtils.getUUID(entryTag.getStringOr("id", ""));
               mountData.put(ability, new Pair<>(uuid, entryTag.getFloatOr("hp", 1f)));
            }
         }catch(Exception e){
            AncestralArchetypes.LOGGER.warn("Failed to parse mount data for ability '{}': {}", key, e.getMessage());
         }
      }
      
      // Parse mount inventory using ItemStackWithSlot codec for backwards compatibility
      this.mountInventory.clearContent();
      for(ItemStackWithSlot stackWithSlot : view.listOrEmpty("mountInventory", ItemStackWithSlot.CODEC)){
         if(stackWithSlot.isValidInContainer(this.mountInventory.getItems().size())){
            this.mountInventory.getItems().set(stackWithSlot.slot(), stackWithSlot.stack());
         }
      }
      
      // Parse backpack inventory using ItemStackWithSlot codec for backwards compatibility
      this.backpackInventory.clearContent();
      for(ItemStackWithSlot stackWithSlot : view.listOrEmpty("backpackInventory", ItemStackWithSlot.CODEC)){
         if(stackWithSlot.isValidInContainer(this.backpackInventory.getItems().size())){
            this.backpackInventory.getItems().set(stackWithSlot.slot(), stackWithSlot.stack());
         }
      }
   }
   
   @Override
   public void writeNbt(CompoundTag tag){
      tag.putString("username", username);
      tag.putBoolean("giveReminders", giveReminders);
      tag.putBoolean("gliderActive", gliderActive);
      tag.putBoolean("hoverActive", hoverActive);
      tag.putBoolean("fortifyActive", fortifyActive);
      tag.putInt("deathReductionSizeLevel", deathReductionSizeLevel);
      tag.putFloat("glideTime", glideTime);
      tag.putFloat("hoverTime", hoverTime);
      tag.putFloat("fortifyTime", fortifyTime);
      tag.putFloat("savedFlySpeed", savedFlySpeed);
      tag.putInt("leapCooldown", leapCooldown);
      tag.putInt("leapCharge", leapCharge);
      tag.putInt("gliderColor", gliderColor);
      tag.putInt("helmetColor", helmetColor);
      tag.putInt("archetypeChangesAllowed", archetypeChangesAllowed);
      tag.putInt("giveItemsCooldown", giveItemsCooldown);
      tag.putInt("oxidationTicks", oxidationTicks);
      tag.putInt("oxidationPauseTicks", oxidationPauseTicks);
      tag.putInt("oxidationBoostTicks", oxidationBoostTicks);
      tag.putDouble("oxidationBoostMultiplier", oxidationBoostMultiplier);
      tag.putInt("oxidationPauseDuration", oxidationPauseDuration);
      tag.putInt("oxidationBoostDuration", oxidationBoostDuration);
      tag.putBoolean("showOxidationBar", showOxidationBar);
      tag.putFloat("loginHealth", healthUpdate);
      tag.putInt("horseMarking", horseMarking.getId());
      tag.putInt("horseColor", horseColor.getId());
      tag.putLong("ticksSinceArchetypeChange", ticksSinceArchetypeChange);
      tag.putInt("metamorphTime", metamorphTime);
      tag.putInt("metamorphFuseTime", metamorphFuseTime);
      tag.putBoolean("metamorphTntShield", metamorphTntShield);
      tag.putString("activeMetamorph", activeMetamorph != null ? activeMetamorph.name() : "");
      tag.putLong("creakingRespawnDeathTick", creakingRespawnDeathTick);
      
      if(mountName != null) tag.putString("mountName", mountName);
      tag.putString("subArchetype", subArchetypeId);
      tag.putString("gliderTrimMaterial", gliderTrimMaterial == null ? "" : gliderTrimMaterial.getRegisteredName());
      tag.putString("helmetTrimMaterial", helmetTrimMaterial == null ? "" : helmetTrimMaterial.getRegisteredName());
      
      // Serialize potion brewer stack as SNBT string
      if(!potionBrewerStack.isEmpty()){
         tag.putString("potionBrewerStack", itemStackToSnbt(potionBrewerStack));
      }
      
      // Serialize cooldowns
      CompoundTag cooldownTag = new CompoundTag();
      for(Map.Entry<ArchetypeAbility, CooldownEntry> entry : abilityCooldowns.entrySet()){
         CompoundTag cooldownAbilityTag = new CompoundTag();
         cooldownAbilityTag.putInt("cooldown", entry.getValue().getCooldown());
         cooldownAbilityTag.putInt("duration", entry.getValue().getTotalDuration());
         cooldownTag.put(entry.getKey().id(), cooldownAbilityTag);
      }
      tag.put("cooldowns", cooldownTag);
      
      // Serialize mount data
      CompoundTag mountDataTag = new CompoundTag();
      mountData.forEach((ability, pair) -> {
         CompoundTag tagEntry = new CompoundTag();
         tagEntry.putString("id", pair.getFirst() != null ? pair.getFirst().toString() : "");
         tagEntry.putFloat("hp", pair.getSecond());
         mountDataTag.put(ability.id(), tagEntry);
      });
      tag.put("mountData", mountDataTag);
      
      // Serialize mount inventory using ItemStackWithSlot codec
      if(BorisLib.SERVER != null){
         RegistryOps<Tag> ops = BorisLib.SERVER.registryAccess().createSerializationContext(NbtOps.INSTANCE);
         ListTag mountInvList = new ListTag();
         for(int i = 0; i < mountInventory.getItems().size(); ++i){
            ItemStack itemStack = mountInventory.getItems().get(i);
            if(!itemStack.isEmpty()){
               ItemStackWithSlot.CODEC.encodeStart(ops, new ItemStackWithSlot(i, itemStack)).result().ifPresent(mountInvList::add);
            }
         }
         tag.put("mountInventory", mountInvList);
         
         ListTag backpackInvList = new ListTag();
         for(int i = 0; i < backpackInventory.getItems().size(); ++i){
            ItemStack itemStack = backpackInventory.getItems().get(i);
            if(!itemStack.isEmpty()){
               ItemStackWithSlot.CODEC.encodeStart(ops, new ItemStackWithSlot(i, itemStack)).result().ifPresent(backpackInvList::add);
            }
         }
         tag.put("backpackInventory", backpackInvList);
      }
   }
   
   /**
    * Looks the saved archetype id up again if the lookup changed since the last time. Only runs on the server
    * thread; other threads keep the last resolved result.
    */
   private void resolveSubArchetype(){
      int generation = ArchetypeLookup.generation();
      if(this.resolvedGeneration == generation) return;
      if(BorisLib.SERVER == null || !BorisLib.SERVER.isSameThread()) return;
      this.resolvedGeneration = generation;
      this.subArchetype = this.subArchetypeId.isEmpty() ? null : ArchetypeLookup.getSubArchetype(this.subArchetypeId);
      this.calculateAbilities();
   }
   
   private void calculateAbilities(){
      if(this.subArchetype == null){
         this.abilities = Set.of();
         return;
      }
      Set<ArchetypeAbility> abilities = new HashSet<>(subArchetype.getActualAbilities());
      
      if(activeMetamorph == MetamorphTypes.SCULK){
         abilities.add(ArchetypeRegistry.NEARSIGHTED);
         abilities.add(ArchetypeRegistry.ECHOLOCATION);
      }else if(activeMetamorph == MetamorphTypes.GOLD || activeMetamorph == MetamorphTypes.IRON || activeMetamorph == MetamorphTypes.NETHERITE){
         abilities.remove(ArchetypeRegistry.BOUNCY);
         abilities.remove(ArchetypeRegistry.JUMPY);
      }else if(activeMetamorph == MetamorphTypes.WOOL || activeMetamorph == MetamorphTypes.ICE){
         abilities.add(ArchetypeRegistry.LIGHTWEIGHT);
         abilities.remove(ArchetypeRegistry.BOUNCY);
      }
      this.abilities = abilities;
   }
   
   public Set<ArchetypeAbility> getAbilities(){
      resolveSubArchetype();
      return this.abilities;
   }
   
   public int getAbilityCooldown(ArchetypeAbility ability){
      return abilityCooldowns.getOrDefault(ability, new CooldownEntry(0)).getCooldown();
   }
   
   public float getAbilityCooldownPercent(ArchetypeAbility ability){
      return abilityCooldowns.getOrDefault(ability, new CooldownEntry(0)).getPercentage();
   }
   
   public ItemStack getPotionStack(){
      return this.potionBrewerStack.copy();
   }
   
   public float getGlideTime(){
      return this.glideTime;
   }
   
   public int getMaxGlideTime(){
      return ArchetypeConfig.getInt(this, ArchetypeRegistry.GLIDER_DURATION);
   }
   
   public float getHoverTime(){
      return this.hoverTime;
   }
   
   public int getMaxHoverTime(){
      return ArchetypeConfig.getInt(this, ArchetypeRegistry.SLOW_HOVER_FLIGHT_DURATION);
   }
   
   public float getFortifyTime(){
      return this.fortifyTime;
   }
   
   public int getMaxFortifyTime(){
      return ArchetypeConfig.getInt(this, ArchetypeRegistry.FORTIFY_DURATION);
   }
   
   public boolean isFortifyActive(){
      return this.fortifyActive;
   }
   
   public void setFortifyActive(boolean fortifyActive){
      this.fortifyActive = fortifyActive;
   }
   
   public UUID getMountEntity(ArchetypeAbility ability){
      Pair<UUID, Float> data = this.mountData.get(ability);
      if(data != null){
         return data.getFirst();
      }else{
         return null;
      }
   }
   
   public float getMountHealth(ArchetypeAbility ability){
      Pair<UUID, Float> data = this.mountData.get(ability);
      if(data != null){
         return data.getSecond();
      }else{
         return 0f;
      }
   }
   
   public boolean hasAbility(ArchetypeAbility ability){
      resolveSubArchetype();
      if(this.subArchetype == null) return false;
      return abilities.contains(ability);
   }
   
   public int getDeathReductionSizeLevel(){
      return this.deathReductionSizeLevel;
   }
   
   public UUID getPlayerID(){
      return playerID;
   }
   
   public String getUsername(){
      return this.username;
   }
   
   private void setUsername(String username){
      this.username = username != null ? username : "";
   }
   
   public SubArchetype getSubArchetype(){
      resolveSubArchetype();
      return this.subArchetype;
   }
   
   public String getSubArchetypeId(){
      return this.subArchetypeId;
   }
   
   public Archetype getArchetype(){
      SubArchetype subArchetype = getSubArchetype();
      return subArchetype == null ? null : subArchetype.getArchetype();
   }
   
   // Colors for ability messages, safe when the archetype was just removed or its class failed to load
   public int getArchetypeColor(){
      SubArchetype subArchetype = getSubArchetype();
      return subArchetype == null ? 0xFFFFFF : subArchetype.getColor();
   }

   public int getClassColor(){
      Archetype archetype = getArchetype();
      return archetype == null ? getArchetypeColor() : archetype.color();
   }

   public SimpleContainer getMountInventory(){
      return this.mountInventory;
   }
   
   public SimpleContainer getBackpackInventory(){
      return this.backpackInventory;
   }
   
   public Markings getHorseMarking(){
      return this.horseMarking;
   }
   
   public Variant getHorseColor(){
      return this.horseColor;
   }
   
   public String getMountName(){
      return this.mountName;
   }
   
   public int getGliderColor(){
      return this.gliderColor;
   }
   
   public int getHelmetColor(){
      return this.helmetColor;
   }
   
   public Holder<TrimMaterial> getGliderTrimMaterial(){
      return this.gliderTrimMaterial;
   }
   
   public Holder<TrimMaterial> getHelmetTrimMaterial(){
      return this.helmetTrimMaterial;
   }
   
   public void metamorph(MetamorphTypes type, ServerPlayer player){
      this.activeMetamorph = type;
      this.metamorphFuseTime = 0;
      this.metamorphTntShield = false;
      this.metamorphTime = type == null ? 0 : ArchetypeConfig.getInt(this, ArchetypeRegistry.METAMORPH_ABILITY_DURATION);
      calculateAbilities();
      resetVibrationSystem(player);
      
      if(this.activeMetamorph == null){
         ItemStack headStack = player.getItemBySlot(EquipmentSlot.HEAD);
         String hiddenHelmetModel = archetypes$ITEM_DATA.getStringProperty(headStack, METAMORPH_HIDDEN_MODEL);
         if(!hiddenHelmetModel.isEmpty()){
            ArchetypeUtils.removeMetamorphHelmetTags(headStack);
         }else if(headStack.is(ArchetypeRegistry.METAMORPH_HELMET_ITEM)){
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
         }
      }
   }
   
   public boolean isMetamorphed(){
      return this.activeMetamorph != null;
   }
   
   public MetamorphTypes getMetamorph(){
      return this.activeMetamorph;
   }
   
   public int getMetamorphTime(){
      return this.metamorphTime;
   }
   
   public int getMetamorphFuseTime(){
      return metamorphFuseTime;
   }
   
   public boolean canMetamorphTntDeathShield(){
      return !this.metamorphTntShield;
   }
   
   public void metamorphIgniteFire(ServerPlayer player){
      metamorphTNTPrime(player, ArchetypeConfig.getInt(this, ArchetypeRegistry.METAMORPH_TNT_FIRE_FUSE_TIME));
   }
   
   public void metamorphIgniteExplosion(ServerPlayer player){
      metamorphTNTPrime(player, ArchetypeConfig.getInt(this, ArchetypeRegistry.METAMORPH_TNT_EXPLOSION_FUSE_TIME));
   }
   
   public void metamorphIgniteDeath(ServerPlayer player){
      int fuseTime = ArchetypeConfig.getInt(this, ArchetypeRegistry.METAMORPH_TNT_DEATH_FUSE_TIME);
      if(this.metamorphFuseTime <= 0){
         metamorphTNTPrime(player, fuseTime);
      }
      if(!metamorphTntShield){
         float curAbs = player.getAbsorptionAmount();
         float addedAbs = ArchetypeConfig.getFloat(this, ArchetypeRegistry.METAMORPH_TNT_DEATH_ABSORPTION_HP);
         BorisLib.addTickTimerCallback(new MetamorphTNTShieldCallback(fuseTime, player, addedAbs));
         MinecraftUtils.addMaxAbsorption(player, archetypesId(ArchetypeRegistry.BERRY_EATER.id()), addedAbs);
         player.setAbsorptionAmount((curAbs + addedAbs));
      }
      metamorphTntShield = true;
   }
   
   private void metamorphTNTPrime(ServerPlayer player, int time){
      if(activeMetamorph == MetamorphTypes.TNT && metamorphFuseTime == 0){
         metamorphFuseTime = time;
         SoundUtils.playSound(player.level(), BlockPos.containing(player.position()), SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 2.0f, 0.5f);
      }
   }
   
   public boolean canChangeArchetype(){
      return this.archetypeChangesAllowed > 0 && this.ticksSinceArchetypeChange > CONFIG.getInt(ArchetypeRegistry.ARCHETYPE_CHANGE_COOLDOWN);
   }
   
   public boolean giveReminders(){
      return this.giveReminders;
   }
   
   public long getTicksSinceArchetypeChange(){
      return this.ticksSinceArchetypeChange;
   }
   
   public void setSubarchetype(ServerPlayer player, SubArchetype subarchetype){
      if(!player.getUUID().equals(playerID)) return;
      this.subArchetype = subarchetype;
      this.subArchetypeId = subarchetype == null ? "" : subarchetype.getId();
      this.resolvedGeneration = ArchetypeLookup.generation();
      metamorph(null, player);
      this.calculateAbilities();
      resetDeathReductionSizeLevel(player);
      resetVibrationSystem(player);
      this.tooltipSignature = 0;
      ArchetypeUtils.refreshTooltips(player);
   }
   
   public void changeDeathReductionSizeLevel(ServerPlayer player, boolean decrease){
      if(!player.getUUID().equals(playerID)) return;
      if(this.deathReductionSizeLevel > 0 && decrease){
         this.deathReductionSizeLevel--;
      }else if(!decrease){
         this.deathReductionSizeLevel++;
      }else{
         return;
      }
      
      MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), true);
      MinecraftUtils.attributeEffect(player, Attributes.SCALE, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), true);
      
      double scale = -(1 - Math.pow(0.5, this.deathReductionSizeLevel));
      MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, scale, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), false);
      MinecraftUtils.attributeEffect(player, Attributes.SCALE, scale, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), false);
      player.setHealth(player.getMaxHealth());
   }
   
   
   public void resetDeathReductionSizeLevel(ServerPlayer player){
      if(!player.getUUID().equals(playerID)) return;
      this.deathReductionSizeLevel = 0;
      MinecraftUtils.attributeEffect(player, Attributes.MAX_HEALTH, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), true);
      MinecraftUtils.attributeEffect(player, Attributes.SCALE, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, archetypesId("death_reduction_size_level"), true);
   }
   
   public void setAbilityCooldown(ArchetypeAbility ability, int ticks){
      this.abilityCooldowns.put(ability, new CooldownEntry(ticks));
   }

   public int getOxidationTicks(){
      return this.oxidationTicks;
   }

   public void setOxidationTicks(int ticks){
      this.oxidationTicks = Mth.clamp(ticks, 0, getOxidationPeriod());
   }

   // Oxidation as a decimal from 0 (fresh) to 1 (fully oxidized), for lerping
   public double getOxidation(){
      return Mth.clamp((double) this.oxidationTicks / getOxidationPeriod(), 0.0, 1.0);
   }

   public void setOxidation(double percent){
      setOxidationTicks((int) Math.round(Mth.clamp(percent, 0.0, 1.0) * getOxidationPeriod()));
   }

   public int getOxidationPauseTicks(){
      return this.oxidationPauseTicks;
   }

   public void setOxidationPauseTicks(int ticks){
      this.oxidationPauseTicks = Math.max(0, ticks);
      this.oxidationPauseDuration = this.oxidationPauseTicks;
   }

   public boolean isOxidationPaused(){
      return this.oxidationPauseTicks > 0;
   }

   // Wax Shield gets weaker the more oxidized the player is, only players with Oxidizes have any oxidation
   public double getWaxShieldHealthMultiplier(){
      if(!hasAbility(ArchetypeRegistry.OXIDIZES)) return 1.0;
      return Mth.lerp(getOxidation(), 1.0, ArchetypeConfig.getDouble(this, ArchetypeRegistry.WAX_SHIELD_OXIDATION_HEALTH_REDUCTION));
   }

   public double getWaxShieldDurationMultiplier(){
      if(!hasAbility(ArchetypeRegistry.OXIDIZES)) return 1.0;
      return Mth.lerp(getOxidation(), 1.0, ArchetypeConfig.getDouble(this, ArchetypeRegistry.WAX_SHIELD_OXIDATION_DURATION_REDUCTION));
   }

   // The max health oxidation adds, a fraction of the Half-Sized reduced max health scaled by how oxidized the player is
   public float getOxidationHealthBonus(ServerPlayer player){
      return (float) (getOxidationHealthMultiplier() * player.getAttributeBaseValue(Attributes.MAX_HEALTH));
   }

   // The fraction of base max health that oxidation adds back over the Half-Sized reduction, in steps so the attribute isn't resent every tick
   public double getOxidationHealthMultiplier(){
      if(!hasAbility(ArchetypeRegistry.OXIDIZES)) return 0;
      double raw = getOxidation() * ArchetypeConfig.getDouble(this, ArchetypeRegistry.OXIDATION_HEALTH_BONUS) * ArchetypeUtils.HALF_SIZED_HEALTH_REDUCTION;
      return Math.round(raw / OXIDATION_HEALTH_STEP) * OXIDATION_HEALTH_STEP;
   }

   public int getOxidationBoostTicks(){
      return this.oxidationBoostTicks;
   }

   // A stronger boost replaces the current one and a weaker one is ignored, equal boosts extend the time
   public void boostOxidation(double multiplier, int ticks){
      boolean active = this.oxidationBoostTicks > 0;
      if(ticks <= 0 || (active && multiplier < this.oxidationBoostMultiplier)) return;
      boolean extend = active && multiplier == this.oxidationBoostMultiplier;
      this.oxidationBoostMultiplier = multiplier;
      this.oxidationBoostTicks = extend ? this.oxidationBoostTicks + ticks : ticks;
      this.oxidationBoostDuration = this.oxidationBoostTicks;
   }

   public double getOxidationBoostMultiplier(){
      return this.oxidationBoostTicks > 0 ? this.oxidationBoostMultiplier : 1.0;
   }

   public UUID getLastStormBolt(){
      return this.lastStormBolt;
   }

   public void setLastStormBolt(UUID bolt){
      this.lastStormBolt = bolt;
   }

   // Ticks spent airborne while falling or using an aerial ability, resets on landing
   public int getWindriderAirTicks(){
      return this.windriderAirTicks;
   }

   public void setWindriderAirTicks(int ticks){
      this.windriderAirTicks = Math.max(0, ticks);
   }

   public int getMeowCooldown(){
      return this.meowCooldown;
   }

   public void setMeowCooldown(int ticks){
      this.meowCooldown = Math.max(0, ticks);
   }

   private int getOxidationPeriod(){
      return Math.max(1, ArchetypeConfig.getInt(this, ArchetypeRegistry.OXIDATION_PERIOD));
   }

   // Ends any wax pause or food boost, the oxidation level itself is kept
   public void clearOxidationTimers(){
      this.oxidationPauseTicks = 0;
      this.oxidationPauseDuration = 0;
      this.oxidationBoostTicks = 0;
      this.oxidationBoostDuration = 0;
      this.oxidationBoostMultiplier = 1.0;
   }

   public boolean showOxidationBar(){
      return this.showOxidationBar;
   }

   public void setShowOxidationBar(boolean show){
      this.showOxidationBar = show;
   }

   public void removeOxidationBar(){
      if(this.oxidationBar == null) return;
      this.oxidationBar.removeAllPlayers();
      this.oxidationBar = null;
   }

   private void handleOxidationBar(ServerPlayer player){
      if(!this.showOxidationBar || !hasAbility(ArchetypeRegistry.OXIDIZES)){
         removeOxidationBar();
         return;
      }

      double oxidation = getOxidation();
      int stage = (int) Math.round(oxidation * (OXIDATION_SPRITES.length - 1));
      Component title = oxidationBarTitle(stage);
      BossEvent.BossBarColor color = OXIDATION_BAR_COLORS[stage];
      if(this.oxidationBar == null){
         this.oxidationBar = new ServerBossEvent(UUID.randomUUID(), title, color, BossEvent.BossBarOverlay.PROGRESS);
      }
      // The boss event only sends a packet when a value changes, progress is stepped so it doesn't change every tick
      this.oxidationBar.setName(title);
      this.oxidationBar.setColor(color);
      this.oxidationBar.setProgress(Math.round(oxidation * OXIDATION_BAR_STEPS) / (float) OXIDATION_BAR_STEPS);

      // A respawned or rejoined player is a new object
      if(this.oxidationBar.getPlayers().stream().noneMatch(viewer -> viewer == player)){
         this.oxidationBar.removeAllPlayers();
         this.oxidationBar.addPlayer(player);
      }
   }

   // The title between two copper block icons, a pause is shown over a boost when both are running
   private Component oxidationBarTitle(int stage){
      MutableComponent text;
      if(this.oxidationPauseTicks > 0){
         text = Component.translatable("text.ancestralarchetypes.oxidation_bar_paused")
               .append(Component.literal(" " + miniBar(this.oxidationPauseTicks, this.oxidationPauseDuration)))
               .withColor(0xF9B233);
      }else if(this.oxidationBoostTicks > 0){
         text = Component.translatable("text.ancestralarchetypes.oxidation_bar_accelerated")
               .append(Component.literal(" " + miniBar(this.oxidationBoostTicks, this.oxidationBoostDuration)))
               .withColor(0x4FD1A5);
      }else{
         text = Component.translatable("text.ancestralarchetypes.oxidation_bar").withColor(0xE27D4F);
      }
      // Only the text is colored, a color on the parent would tint the icons
      AtlasSprite sprite = OXIDATION_SPRITES[stage];
      return Component.literal("")
            .append(Component.object(sprite))
            .append(Component.literal(" "))
            .append(text)
            .append(Component.literal(" "))
            .append(Component.object(sprite));
   }

   // The time remaining as pipes on the right, '.' and '|' are the same width so the title doesn't shift
   private static String miniBar(int remaining, int duration){
      int filled = Mth.clamp(Mth.ceil((double) remaining * MINI_BAR_LENGTH / Math.max(1, Math.max(remaining, duration))), 0, MINI_BAR_LENGTH);
      return "[" + ".".repeat(MINI_BAR_LENGTH - filled) + "|".repeat(filled) + "]";
   }
   
   // Item tooltips are built when a stack is sent, so they are resent when the text they show would change
   private void handleTooltips(ServerPlayer player){
      if(player.tickCount % 10 != 0) return;
      int signature = 0;
      if(hasAbility(ArchetypeRegistry.WAX_SHIELD) && hasAbility(ArchetypeRegistry.OXIDIZES)){
         double shield = Math.min(ArchetypeConfig.getDouble(this, ArchetypeRegistry.WAX_SHIELD_MAX_HEALTH), ArchetypeConfig.getDouble(this, ArchetypeRegistry.WAX_SHIELD_HEALTH) * getWaxShieldHealthMultiplier());
         double duration = ArchetypeConfig.getInt(this, ArchetypeRegistry.WAX_SHIELD_DURATION) * getWaxShieldDurationMultiplier();
         signature = Objects.hash(Math.round(shield / 2.0 * 1000), Math.round(duration / 20.0 * 1000));
      }
      if(signature != this.tooltipSignature){
         this.tooltipSignature = signature;
         ArchetypeUtils.refreshTooltips(player);
      }
   }

   private void handleOxidation(){
      if(!hasAbility(ArchetypeRegistry.OXIDIZES)){
         this.oxidationTicks = 0;
         this.oxidationPauseTicks = 0;
         this.oxidationBoostTicks = 0;
         this.oxidationBoostMultiplier = 1.0;
         this.oxidationRemainder = 0;
         return;
      }

      boolean boosted = this.oxidationBoostTicks > 0;
      if(this.oxidationPauseTicks > 0){
         // A boost waits out the pause instead of running down while it can't do anything
         this.oxidationPauseTicks--;
         return;
      }
      if(boosted) this.oxidationBoostTicks--;
      if(this.oxidationTicks < getOxidationPeriod()){
         // Oxidized copper speeds oxidation up, the rate is tracked as a fraction so non-whole rates still add up
         this.oxidationRemainder += boosted ? this.oxidationBoostMultiplier : 1.0;
         int whole = (int) this.oxidationRemainder;
         this.oxidationRemainder -= whole;
         this.oxidationTicks += whole;
      }
      this.oxidationTicks = Math.min(this.oxidationTicks, getOxidationPeriod());
   }
   
   public void playerJoin(ServerPlayer player){
      this.username = player.getScoreboardName();
      resolveSubArchetype();
      calculateAbilities();
      resetVibrationSystem(player);
      SubArchetype subArchetype = getSubArchetype();
      if(!this.subArchetypeId.isEmpty() && (subArchetype == null || !subArchetype.isEnabled())){
         archetypeUnavailable(player);
      }
   }
   
   public void tick(ServerPlayer player){
      if(!player.getUUID().equals(playerID)) return;
      if(username.isBlank()){
         username = player.getScoreboardName();
      }
      abilityCooldowns.forEach((ability, cooldown) -> cooldown.tick());
      if(creakingRespawnGraceTicks > 0) creakingRespawnGraceTicks--;
      if(meowCooldown > 0) meowCooldown--;


      handleOxidation();
      handleOxidationBar(player);
      handleTooltips(player);
      handleGlider(player);
      handleHover(player);
      handleFortify(player);
      handleLeap(player);
      handleMetamorph(player);
      if(hasAbility(ArchetypeRegistry.ECHOLOCATION) && vibrationSystem != null){
         vibrationSystem.tick(player);
      }
      if(hasAbility(ArchetypeRegistry.CREAKING_HEART)){
         if(getCreakingHeart() != null && !creakingHeart.isAlive()){
            this.creakingHeart = null;
         }
      }else{
         this.creakingHeart = null;
      }
      
      if(this.giveItemsCooldown > 0) this.giveItemsCooldown--;
      
      if(CONFIG.getBoolean(ArchetypeRegistry.CAN_ALWAYS_CHANGE_ARCHETYPE) && !this.canChangeArchetype()){
         this.archetypeChangesAllowed++;
      }
      
      ticksSinceArchetypeChange++;
   }
   
   private void handleMetamorph(ServerPlayer player){
      if(this.activeMetamorph == null) return;
      if(this.metamorphTime > 0){
         this.metamorphTime--;
         if(this.metamorphTime <= 0 && this.metamorphFuseTime <= 0){
            metamorph(null, player);
            return;
         }
      }
      
      ItemStack headSlot = player.getItemBySlot(EquipmentSlot.HEAD);
      if(headSlot.isEmpty()){
         ItemStack helmet = new ItemStack(ArchetypeRegistry.METAMORPH_HELMET_ITEM);
         Identifier modelId = this.activeMetamorph.getBlock().asItem().getDefaultInstance().get(DataComponents.ITEM_MODEL);
         helmet.set(DataComponents.ITEM_MODEL, modelId);
         archetypes$ITEM_DATA.putProperty(helmet, METAMORPH_VISIBLE_MODEL, modelId.toString());
         player.setItemSlot(EquipmentSlot.HEAD, helmet);
      }else{
         ArchetypeUtils.addMetamorphHelmetTags(headSlot, this.activeMetamorph);
      }
      
      if(this.metamorphFuseTime > 0){
         if(--this.metamorphFuseTime == 0){
            this.metamorphTntShield = true;
            float explosionPower = ArchetypeConfig.getFloat(this, ArchetypeRegistry.METAMORPH_TNT_EXPLOSION_POWER);
            boolean damageBlocks = ArchetypeConfig.getBoolean(this, ArchetypeRegistry.METAMORPH_TNT_DAMAGES_BLOCKS);
            DamageSource dmgSource = player.damageSources().source(ArchetypeRegistry.METAMORPH_TNT, player, player);
            player.hurtServer(player.level(), player.damageSources().source(ArchetypeRegistry.METAMORPH_TNT_EXECUTE, player, player), Float.MAX_VALUE);
            player.level().explode(null, dmgSource, null, player.getX(), player.getY(), player.getZ(), explosionPower, false, damageBlocks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
         }else{
            String time = TextUtils.readableDouble((double) this.metamorphFuseTime / 20.0, 1);
            ChatFormatting style = this.metamorphFuseTime % 20 > 10 ? ChatFormatting.RED : ChatFormatting.GOLD;
            MutableComponent message = Component.literal("")
                  .append(Component.object(MetamorphTypes.TNT.getSprite()))
                  .append(Component.literal(" ⚠ ").withStyle(style))
                  .append(Component.literal(time + " ").withStyle(style))
                  .append(Component.translatable("text.ancestralarchetypes.seconds").withStyle(style))
                  .append(Component.literal(" ⚠ ").withStyle(style))
                  .append(Component.object(MetamorphTypes.TNT.getSprite()));
            player.sendSystemMessage(message, true);
            
            Vec3 playerCenter = player.position().add(0, player.getBbHeight() / 2.0, 0);
            player.level().sendParticles(ParticleTypes.SMOKE, playerCenter.x, playerCenter.y, playerCenter.z, 3, 0.25, 0.25, 0.25, 0.1);
            player.level().sendParticles(ParticleTypes.FLAME, playerCenter.x, playerCenter.y, playerCenter.z, 1, 0.25, 0.25, 0.25, 0.1);
         }
         return;
      }
      
      if(this.metamorphTime % 5 == 0){
         MutableComponent blockComp = Component.object(this.activeMetamorph.getSprite());
         int maxMetamorphTime = ArchetypeConfig.getInt(this, ArchetypeRegistry.METAMORPH_ABILITY_DURATION);
         double percentage = (double) this.metamorphTime / maxMetamorphTime;
         TextUtils.energyBar(player, percentage, 10,
               Component.literal("").append(ArchetypeRegistry.METAMORPH.getName().withColor(getArchetypeColor())).append(": ").append(blockComp).append(" "),
               Component.literal(" ").append(blockComp),
               (style) -> style.withColor(getArchetypeColor()));
      }
      
      if(this.activeMetamorph == MetamorphTypes.ICE){
         boolean reducedParticles = CONFIG.getBoolean(ArchetypeRegistry.REDUCED_PARTICLES);
         double freezeRange = ArchetypeConfig.getDouble(this, ArchetypeRegistry.METAMORPH_ICE_FREEZE_RANGE);
         List<LivingEntity> freezers = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(freezeRange), other -> {
            if(other.isAlliedTo(player)) return false;
            if(other.getUUID().equals(playerID)) return false;
            return other.canFreeze() && !other.isDeadOrDying();
         });
         freezers.forEach(freezer -> freezer.setTicksFrozen(Math.min(freezer.getTicksRequiredToFreeze() + 20, freezer.getTicksFrozen() + 10)));
         
         int coeff = (int) ParticleEffectUtils.particleDensityCoeff(freezeRange);
         if(reducedParticles) coeff = (int) (coeff * 0.3);
         for(int i = 0; i < coeff; i++){
            Vec3 point = MathUtils.randomSpherePoint(player.position(), freezeRange);
            player.level().sendParticles(ParticleTypes.SNOWFLAKE, point.x, point.y, point.z, 1, 0, 0, 0, 0.025);
         }
         
         MetamorphTypes.ICE_WALKER.apply(player.level(), 1, null, player, player.position());
      }else if(this.activeMetamorph == MetamorphTypes.MAGMA){
         boolean reducedParticles = CONFIG.getBoolean(ArchetypeRegistry.REDUCED_PARTICLES);
         double fireRange = ArchetypeConfig.getDouble(this, ArchetypeRegistry.METAMORPH_MAGMA_RANGE);
         int fireTime = ArchetypeConfig.getInt(this, ArchetypeRegistry.METAMORPH_MAGMA_FIRE_DURATION);
         List<LivingEntity> burners = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(fireRange), other -> {
            if(other.isAlliedTo(player)) return false;
            if(other.getUUID().equals(playerID)) return false;
            return !other.fireImmune() && !other.isDeadOrDying();
         });
         burners.forEach(burner -> burner.setRemainingFireTicks(fireTime));
         
         int coeff = (int) ParticleEffectUtils.particleDensityCoeff(fireRange);
         if(reducedParticles) coeff = (int) (coeff * 0.3);
         for(int i = 0; i < coeff; i++){
            Vec3 point = MathUtils.randomSpherePoint(player.position(), fireRange);
            player.level().sendParticles(ParticleTypes.SMALL_FLAME, point.x, point.y, point.z, 1, 0, 0, 0, 0.05);
         }
      }else if(this.activeMetamorph == MetamorphTypes.BOOKSHELF && this.metamorphTime % 5 == 0){
         for(BlockPos blockPos : BlockPos.betweenClosed(player.getBoundingBox().inflate(4))){
            if(player.level().getBlockState(blockPos).is(Blocks.ENCHANTING_TABLE)){
               TrailParticleOption particle = new TrailParticleOption(Vec3.atCenterOf(blockPos), 0xfcf7ea, 60);
               player.level().sendParticles(particle, player.getX(), player.getY() + player.getBbHeight() / 2.0, player.getZ(), 2, 0.5, 0.5, 0.5, 0);
            }
         }
      }
   }
   
   private void handleFortify(ServerPlayer player){
      if(!player.getUUID().equals(playerID)) return;
      if(!this.fortifyActive){
         this.fortifyTime = (float) Math.min(ArchetypeConfig.getInt(this, ArchetypeRegistry.FORTIFY_DURATION), this.fortifyTime + ArchetypeConfig.getDouble(this, ArchetypeRegistry.FORTIFY_RECOVERY_TIME));
      }else{
         this.fortifyTime--;
         if((int) this.fortifyTime % 2 == 0){
            double height = player.getBbHeight() / 2 * (Math.sin(Math.PI * 2.0 / 60.0 * fortifyTime) + 1);
            ParticleEffectUtils.circle((ServerLevel) player.level(), null, player.position().add(0, height, 0), ParticleTypes.END_ROD, player.getBbWidth(), (int) (player.getBbWidth() * 12), 1, 0, 0);
         }
      }
   }
   
   private void handleLeap(ServerPlayer player){
      if(!player.getUUID().equals(playerID)) return;
      if((!player.isShiftKeyDown() || !player.onGround()) && this.leapCharge > 0) this.leapCharge = 0;
      if(this.leapCooldown > 0){
         // The cooldown keeps running after the ability is lost, but the bar is only shown to players who can leap
         if(hasAbility(ArchetypeRegistry.LEAP)){
            int color = getArchetypeColor();
            TextUtils.energyBar(player, (double) this.leapCooldown / Math.max(1, ArchetypeConfig.getInt(this, ArchetypeRegistry.LEAP_COOLDOWN)), 10,
                  Component.literal("\uD83E\uDD7E ").withColor(color),
                  Component.literal(" \uD83E\uDD7E").withColor(color),
                  (style) -> style.withColor(color));
         }
         
         this.leapCooldown--;
      }
      if(!hasAbility(ArchetypeRegistry.LEAP) || this.leapCooldown > 0) return;
      
      if(player.isShiftKeyDown() && player.onGround()){
         int maxLeapCharge = ArchetypeConfig.getInt(this, ArchetypeRegistry.LEAP_MAX_CHARGE_TIME);
         if(this.leapCharge < maxLeapCharge){
            this.leapCharge++;
         }
         
         double percentage = (double) this.leapCharge / maxLeapCharge;
         MutableComponent leapMessage = Component.literal("");
         leapMessage.append(Component.literal("\uD83E\uDD7E [").withColor(getArchetypeColor()));
         for(int i = 0; i < 20; i++){
            if(percentage * 20 > i){
               leapMessage.append(Component.literal("|").withColor(getClassColor()));
            }else{
               leapMessage.append(Component.literal(".").withColor(getClassColor()));
            }
         }
         leapMessage.append(Component.literal("] \uD83E\uDD7E").withColor(getArchetypeColor()));
         player.sendSystemMessage(leapMessage, true);
      }
   }
   
   private void handleGlider(ServerPlayer player){
      if(!player.getUUID().equals(playerID)) return;
      boolean wasGliderActive = this.gliderActive;
      boolean gliderEquipped = player.getItemBySlot(EquipmentSlot.CHEST).is(ArchetypeRegistry.GLIDER_ITEM) || player.getItemBySlot(EquipmentSlot.CHEST).is(ArchetypeRegistry.END_GLIDER_ITEM);
      if(gliderEquipped && player.isFallFlying()){
         if(!wasGliderActive) this.gliderActive = true;
         this.glideTime--;
      }else{
         if(wasGliderActive){
            this.gliderActive = false;
            setAbilityCooldown(ArchetypeRegistry.WING_GLIDER, ArchetypeConfig.getInt(this, ArchetypeRegistry.GLIDER_COOLDOWN));
            setAbilityCooldown(ArchetypeRegistry.ENDER_GLIDER, ArchetypeConfig.getInt(this, ArchetypeRegistry.GLIDER_COOLDOWN));
         }
         if(getAbilityCooldown(ArchetypeRegistry.WING_GLIDER) + getAbilityCooldown(ArchetypeRegistry.ENDER_GLIDER) == 0){
            this.glideTime = (float) Math.min(ArchetypeConfig.getInt(this, ArchetypeRegistry.GLIDER_DURATION), this.glideTime + ArchetypeConfig.getDouble(this, ArchetypeRegistry.GLIDER_RECOVERY_TIME));
         }
      }
      
      if(this.glideTime < 0){
         this.glideTime = 0;
         setAbilityCooldown(ArchetypeRegistry.WING_GLIDER, ArchetypeConfig.getInt(this, ArchetypeRegistry.GLIDER_COOLDOWN));
         setAbilityCooldown(ArchetypeRegistry.ENDER_GLIDER, ArchetypeConfig.getInt(this, ArchetypeRegistry.GLIDER_COOLDOWN));
      }
   }
   
   private void handleHover(ServerPlayer player){
      if(!player.getUUID().equals(playerID)) return;
      boolean canHover = !player.isCreative() && player.getItemBySlot(EquipmentSlot.HEAD).is(ArchetypeRegistry.SLOW_HOVER_ITEM) && getAbilityCooldown(ArchetypeRegistry.SLOW_HOVER) == 0 && this.hoverTime > 0;
      if(SLOW_HOVER_ABILITY.grants(player, VanillaAbilities.ALLOW_FLYING) && !canHover){
         SLOW_HOVER_ABILITY.revokeFrom(player, VanillaAbilities.ALLOW_FLYING);
      }else if(!SLOW_HOVER_ABILITY.grants(player, VanillaAbilities.ALLOW_FLYING) && canHover){
         SLOW_HOVER_ABILITY.grantTo(player, VanillaAbilities.ALLOW_FLYING);
      }
      boolean hovering = !player.isCreative() && VanillaAbilities.ALLOW_FLYING.getTracker(player).isEnabled() &&
            VanillaAbilities.ALLOW_FLYING.getTracker(player).isGrantedBy(SLOW_HOVER_ABILITY) &&
            VanillaAbilities.FLYING.isEnabledFor(player);
      boolean wasHovering = this.hoverActive;
      if(hovering){
         if(!wasHovering){
            this.hoverActive = true;
            SoundUtils.playSound(player.level(), player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.5f, 1.25f);
            SoundUtils.playSound(player.level(), player.blockPosition(), SoundEvents.HARNESS_GOGGLES_DOWN, SoundSource.PLAYERS, 0.5f, 0.8f);
            this.savedFlySpeed = player.getAbilities().getFlyingSpeed();
            player.getAbilities().setFlyingSpeed((float) (ArchetypeConfig.getDouble(this, ArchetypeRegistry.SLOW_HOVER_FLIGHT_SPEED)));
            ((ServerPlayer) player).connection.send(new ClientboundPlayerAbilitiesPacket(player.getAbilities()));
         }
         this.hoverTime--;
         if(player.getRandom().nextDouble() < 0.4)
            ((ServerPlayer) player).level().sendParticles(ParticleTypes.POOF, player.getX(), player.getY() - 0.5, player.getZ(), 1, 0.2, 0.2, 0.2, 0.01);
      }else{
         if(wasHovering){
            this.hoverActive = false;
            setAbilityCooldown(ArchetypeRegistry.SLOW_HOVER, ArchetypeConfig.getInt(this, ArchetypeRegistry.SLOW_HOVER_FLIGHT_COOLDOWN));
            SoundUtils.playSound(player.level(), player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.5f, 0.85f);
            SoundUtils.playSound(player.level(), player.blockPosition(), SoundEvents.HARNESS_GOGGLES_UP, SoundSource.PLAYERS, 0.5f, 0.8f);
            player.getAbilities().setFlyingSpeed(this.savedFlySpeed);
            ((ServerPlayer) player).connection.send(new ClientboundPlayerAbilitiesPacket(player.getAbilities()));
         }
         if(getAbilityCooldown(ArchetypeRegistry.SLOW_HOVER) == 0){
            this.hoverTime = (float) Math.min(ArchetypeConfig.getInt(this, ArchetypeRegistry.SLOW_HOVER_FLIGHT_DURATION), this.hoverTime + ArchetypeConfig.getDouble(this, ArchetypeRegistry.SLOW_HOVER_FLIGHT_RECOVERY_TIME));
         }
      }
      
      if(this.hoverTime < 0){
         this.hoverTime = 0;
         setAbilityCooldown(ArchetypeRegistry.SLOW_HOVER, ArchetypeConfig.getInt(this, ArchetypeRegistry.SLOW_HOVER_FLIGHT_COOLDOWN));
      }
   }
   
   public void resetAbilityCooldowns(){
      abilityCooldowns.forEach((ability, cooldown) -> abilityCooldowns.put(ability, new CooldownEntry(0)));
      this.glideTime = getMaxGlideTime();
      this.hoverTime = getMaxHoverTime();
      this.fortifyTime = getMaxFortifyTime();
      this.ticksSinceArchetypeChange = CONFIG.getInt(ArchetypeRegistry.ARCHETYPE_CHANGE_COOLDOWN);
   }
   
   public void setPotionType(Pair<Item, Holder<Potion>> pair){
      this.potionBrewerStack = pair == null ? ItemStack.EMPTY : PotionContents.createItemStack(pair.getFirst(), pair.getSecond());
   }
   
   public void setMountEntity(ArchetypeAbility ability, UUID uuid){
      Pair<UUID, Float> prev = this.mountData.get(ability);
      if(prev != null){
         this.mountData.put(ability, new Pair<>(uuid, prev.getSecond()));
      }else{
         this.mountData.put(ability, new Pair<>(uuid, 0f));
      }
   }
   
   public void setMountHealth(ArchetypeAbility ability, float health){
      Pair<UUID, Float> prev = this.mountData.get(ability);
      if(prev != null){
         this.mountData.put(ability, new Pair<>(prev.getFirst(), health));
      }else{
         this.mountData.put(ability, new Pair<>(null, health));
      }
   }
   
   public void setMountName(String name){
      this.mountName = name;
   }
   
   public void setHorseVariant(Variant color, Markings marking){
      this.horseMarking = marking;
      this.horseColor = color;
   }
   
   public void setGliderColor(int color){
      this.gliderColor = color;
   }
   
   public void setHelmetColor(int color){
      this.helmetColor = color;
   }
   
   public void setGliderTrimMaterial(Holder<TrimMaterial> material){
      this.gliderTrimMaterial = material;
   }
   
   public void setHelmetTrimMaterial(Holder<TrimMaterial> material){
      this.helmetTrimMaterial = material;
   }
   
   public int getLeapCharge(){
      return leapCharge;
   }
   
   public void leap(ServerPlayer player){
      double maxCharge = ArchetypeConfig.getInt(this, ArchetypeRegistry.LEAP_MAX_CHARGE_TIME);
      double leapPercentage = this.leapCharge / maxCharge;
      double leapMod = ArchetypeConfig.getDouble(this, ArchetypeRegistry.LEAP_JUMP_POWER_MODIFIER);
      double velocity = leapMod * (1.0 + leapPercentage * 0.75);
      double minVert = 15;
      double maxVert = 90;
      
      Vec2 lookAngles = player.getRotationVector();
      double newVert = (maxVert - minVert) / maxVert * lookAngles.x + minVert;
      Vec3 newVel = Vec3.directionFromRotation((float) newVert, lookAngles.y).scale(velocity);
      player.setDeltaMovement(newVel);
      player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), newVel));
      
      SoundUtils.playSound(player.level(), player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, (float) (0.25f + leapPercentage * 0.5f), 1.5f);
      player.level().sendParticles(ParticleTypes.POOF, player.getX(), player.getY(), player.getZ(), 5, 0.15, 0.15, 0.15, 0.05);
      
      this.leapCharge = 0;
      this.leapCooldown = ArchetypeConfig.getInt(this, ArchetypeRegistry.LEAP_COOLDOWN);
      player.setIgnoreFallDamageFromCurrentImpulse(true, player.isIgnoringFallDamageFromCurrentImpulse() && player.currentImpulseImpactPos.y <= player.position().y ? player.currentImpulseImpactPos : player.position());
   }
   
   // Reverts to human when the archetype was disabled or removed, refunding the change and skipping the change cooldown
   public void archetypeUnavailable(ServerPlayer player){
      if(!player.getUUID().equals(playerID)) return;
      changeArchetype(player, null, true);
      increaseAllowedChanges(1);
      this.ticksSinceArchetypeChange = Math.max(this.ticksSinceArchetypeChange, CONFIG.getInt(ArchetypeRegistry.ARCHETYPE_CHANGE_COOLDOWN) + 1L);
      MutableComponent here = Component.translatable("text.ancestralarchetypes.here").withStyle(s -> s
            .withClickEvent(new ClickEvent.RunCommand("/archetypes changeArchetype"))
            .withHoverEvent(new HoverEvent.ShowText(Component.translatable("text.ancestralarchetypes.change_hover")))
            .withColor(ChatFormatting.AQUA).withUnderlined(true));
      player.sendSystemMessage(Component.translatable("text.ancestralarchetypes.archetype_unavailable", here).withStyle(ChatFormatting.GOLD));
   }
   
   public void changeArchetype(ServerPlayer player, SubArchetype archetype, boolean admin){
      if(!player.getUUID().equals(playerID)) return;
      setSubarchetype(player, archetype);
      this.giveItemsCooldown = 0;
      giveAbilityItems(player, true);
      if(!admin) this.archetypeChangesAllowed = Math.max(0, this.archetypeChangesAllowed - 1);
      if(!admin) this.ticksSinceArchetypeChange = 0;
   }
   
   public void increaseAllowedChanges(int num){
      this.archetypeChangesAllowed = Math.max(0, this.archetypeChangesAllowed + num);
   }
   
   public void setReminders(boolean reminders){
      this.giveReminders = reminders;
   }
   
   public void setHealthUpdate(float health){
      if(health >= 0) this.healthUpdate = health;
   }
   
   public boolean giveAbilityItems(ServerPlayer player, boolean shortCooldown){
      if(!player.getUUID().equals(playerID)) return false;
      if(this.giveItemsCooldown > 0) return false;
      
      Set<ArchetypeAbility> abilities = getAbilities();
      Inventory inv = player.getInventory();
      for(ArchetypeAbility ability : abilities){
         if(!ability.active()) continue;
         for(Item item : ITEMS){
            if(item instanceof AbilityItem abilityItem && ability.equals(abilityItem.ability)){
               boolean found = false;
               for(int i = 0; i < inv.getContainerSize(); i++){
                  ItemStack stack = inv.getItem(i);
                  if(stack.is(abilityItem)){
                     found = true;
                     break;
                  }
               }
               if(!found){
                  MinecraftUtils.giveStacks(player, new ItemStack(item));
                  break;
               }
            }
         }
      }
      this.giveItemsCooldown = shortCooldown ? 100 : 1200;
      
      return true;
   }
   
   public float getHealthUpdate(){
      return healthUpdate;
   }
   
   public void resetVibrationSystem(ServerPlayer player){
      if(hasAbility(ArchetypeRegistry.ECHOLOCATION)){
         if(this.vibrationSystem == null){
            this.vibrationSystem = new EcholocationVibrationSystem(player);
         }else{
            this.vibrationSystem.updatePlayer(player);
         }
      }else if(this.vibrationSystem != null){
         this.vibrationSystem.unregister();
         this.vibrationSystem = null;
      }
   }
   
   public EcholocationVibrationSystem getVibrationSystem(){
      return vibrationSystem;
   }
   
   public CreakingHeartEntity getCreakingHeart(){
      return creakingHeart;
   }
   
   public void setCreakingHeart(CreakingHeartEntity creakingHeart){
      if(hasAbility(ArchetypeRegistry.CREAKING_HEART)){
         this.creakingHeart = creakingHeart;
      }else{
         if(this.creakingHeart != null){
            this.creakingHeart.discard();
         }
         this.creakingHeart = null;
      }
   }
   
   public boolean hasCreakingHeart(){
      if(hasAbility(ArchetypeRegistry.CREAKING_HEART)){
         return creakingHeart != null;
      }else{
         if(this.creakingHeart != null){
            this.creakingHeart.discard();
         }
         this.creakingHeart = null;
      }
      return false;
   }
   
   public long getCreakingRespawnDeathTick(){
      return this.creakingRespawnDeathTick;
   }
   
   public void setCreakingRespawnDeathTick(long tick){
      this.creakingRespawnDeathTick = Math.max(0L, tick);
   }
   
   public boolean isCreakingRespawnActive(){
      return this.creakingRespawnDeathTick > 0L;
   }
   
   public int getCreakingRespawnGraceTicks(){
      return this.creakingRespawnGraceTicks;
   }
   
   public void setCreakingRespawnGraceTicks(int ticks){
      this.creakingRespawnGraceTicks = Math.max(0, ticks);
   }
   
   private static class CooldownEntry {
      private final int totalDuration;
      private int cooldown;
      
      public CooldownEntry(int duration){
         this.totalDuration = duration;
         this.cooldown = duration;
      }
      
      private CooldownEntry(int cooldown, int totalDuration){
         this.totalDuration = totalDuration;
         this.cooldown = cooldown;
      }
      
      public boolean isExpired(){
         return cooldown <= 0;
      }
      
      public boolean tick(){
         if(cooldown > 0) cooldown--;
         return isExpired();
      }
      
      public int getCooldown(){
         return cooldown;
      }
      
      public int getTotalDuration(){
         return totalDuration;
      }
      
      public float getPercentage(){
         if(totalDuration == 0) return 0;
         return (float) cooldown / (float) totalDuration;
      }
   }
}

package net.borisshoes.ancestralarchetypes;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import net.borisshoes.borislib.config.ConfigValue;
import net.borisshoes.borislib.config.IConfigSetting;
import net.borisshoes.borislib.config.values.BooleanConfigValue;
import net.borisshoes.borislib.config.values.DoubleConfigValue;
import net.borisshoes.borislib.config.values.IntConfigValue;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;

import java.util.*;

import static net.borisshoes.ancestralarchetypes.AncestralArchetypes.CONFIG;

public final class ArchetypeConfig {

   private static Map<String, IConfigSetting<?>> overridable;

   private ArchetypeConfig(){}
   
   public static Map<String, IConfigSetting<?>> overridableSettings(){
      if(overridable == null){
         Map<String, IConfigSetting<?>> map = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
         for(ArchetypeAbility ability : ArchetypeRegistry.ABILITIES){
            for(IConfigSetting<?> setting : ability.reliantConfigs()){
               map.put(setting.getName(), setting);
            }
         }
         overridable = Collections.unmodifiableMap(map);
      }
      return overridable;
   }

   public static IConfigSetting<?> getOverridable(String name){
      return name == null ? null : overridableSettings().get(name);
   }

   public static boolean isOverridable(IConfigSetting<?> setting){
      return overridableSettings().get(setting.getName()) == setting;
   }

   public static Object get(SubArchetype subArchetype, IConfigSetting<?> setting){
      if(subArchetype != null){
         Object value = subArchetype.getConfigOverride(setting.getName());
         if(value != null) return value;
      }
      return CONFIG.getValue(setting);
   }

   public static int getInt(SubArchetype subArchetype, IConfigSetting<?> setting){
      return get(subArchetype, setting) instanceof Number number ? number.intValue() : CONFIG.getInt(setting);
   }

   public static double getDouble(SubArchetype subArchetype, IConfigSetting<?> setting){
      return get(subArchetype, setting) instanceof Number number ? number.doubleValue() : CONFIG.getDouble(setting);
   }

   public static float getFloat(SubArchetype subArchetype, IConfigSetting<?> setting){
      return get(subArchetype, setting) instanceof Number number ? number.floatValue() : CONFIG.getFloat(setting);
   }

   public static boolean getBoolean(SubArchetype subArchetype, IConfigSetting<?> setting){
      return get(subArchetype, setting) instanceof Boolean bool ? bool : CONFIG.getBoolean(setting);
   }

   public static int getInt(PlayerArchetypeData profile, IConfigSetting<?> setting){
      return getInt(profile == null ? null : profile.getSubArchetype(), setting);
   }

   public static double getDouble(PlayerArchetypeData profile, IConfigSetting<?> setting){
      return getDouble(profile == null ? null : profile.getSubArchetype(), setting);
   }

   public static float getFloat(PlayerArchetypeData profile, IConfigSetting<?> setting){
      return getFloat(profile == null ? null : profile.getSubArchetype(), setting);
   }

   public static boolean getBoolean(PlayerArchetypeData profile, IConfigSetting<?> setting){
      return getBoolean(profile == null ? null : profile.getSubArchetype(), setting);
   }

   public static int getInt(Entity entity, IConfigSetting<?> setting){
      return getInt(subArchetypeOf(entity), setting);
   }

   public static double getDouble(Entity entity, IConfigSetting<?> setting){
      return getDouble(subArchetypeOf(entity), setting);
   }

   public static float getFloat(Entity entity, IConfigSetting<?> setting){
      return getFloat(subArchetypeOf(entity), setting);
   }

   public static boolean getBoolean(Entity entity, IConfigSetting<?> setting){
      return getBoolean(subArchetypeOf(entity), setting);
   }
   
   private static SubArchetype subArchetypeOf(Entity entity){
      Entity owner = entity;
      if(entity instanceof OwnableEntity ownable){
         owner = ownable.getOwner();
         // getOwner only finds owners in the entity's own level, an owner in another dimension is still online
         if(owner == null && ownable.getOwnerReference() != null && entity.level().getServer() != null){
            owner = entity.level().getServer().getPlayerList().getPlayer(ownable.getOwnerReference().getUUID());
         }
      }else if(entity instanceof TraceableEntity traceable){
         owner = traceable.getOwner();
      }
      return owner instanceof ServerPlayer player ? AncestralArchetypes.profile(player).getSubArchetype() : null;
   }
   
   public static Object parse(IConfigSetting<?> setting, String input) throws CommandSyntaxException{
      ArgumentType<?> type = setting.makeConfigValue().getArgumentType();
      StringReader reader = new StringReader(input.trim());
      Object value = type.parse(reader);
      if(reader.canRead()){
         throw new SimpleCommandExceptionType(Component.translatable("command.ancestralarchetypes.config_invalid_value", input, setting.getName())).create();
      }
      return checkValue(setting, value);
   }
   
   public static Object checkValue(IConfigSetting<?> setting, Object value){
      ConfigValue<?> configValue = setting.makeConfigValue();
      Object normalized = switch(configValue){
         case IntConfigValue ignored when value instanceof Integer || value instanceof Short || value instanceof Byte -> ((Number) value).intValue();
         case DoubleConfigValue ignored when value instanceof Number number -> number.doubleValue();
         case BooleanConfigValue ignored when value instanceof Boolean bool -> bool;
         default -> throw new IllegalArgumentException("Value " + value + " does not fit config " + setting.getName());
      };
      ArgumentType<?> type = configValue.getArgumentType();
      if(type instanceof IntegerArgumentType ints){
         int number = (Integer) normalized;
         if(number < ints.getMinimum() || number > ints.getMaximum()){
            throw new IllegalArgumentException("Value " + number + " is outside the limits of config " + setting.getName());
         }
      }else if(type instanceof DoubleArgumentType doubles){
         double number = (Double) normalized;
         if(number < doubles.getMinimum() || number > doubles.getMaximum()){
            throw new IllegalArgumentException("Value " + number + " is outside the limits of config " + setting.getName());
         }
      }
      return normalized;
   }

   public static String format(Object value){
      return String.valueOf(value);
   }

   static <T> T encode(DynamicOps<T> ops, Object value){
      return switch(value){
         case Integer i -> ops.createInt(i);
         case Double d -> ops.createDouble(d);
         case Boolean b -> ops.createBoolean(b);
         default -> throw new IllegalArgumentException("Unsupported config value " + value);
      };
   }

   static <T> Optional<Object> decode(Dynamic<T> value, IConfigSetting<?> setting){
      return switch(setting.makeConfigValue()){
         case IntConfigValue ignored -> value.asNumber().result().map(number -> number.intValue());
         case DoubleConfigValue ignored -> value.asNumber().result().map(number -> number.doubleValue());
         case BooleanConfigValue ignored -> value.getOps().getBooleanValue(value.getValue()).result().map(bool -> bool);
         default -> Optional.empty();
      };
   }
}

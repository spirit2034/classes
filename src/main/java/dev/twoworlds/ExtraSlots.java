package dev.twoworlds;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

final class ExtraSlots {
    record Slot(String id,ItemStack old,Consumer<ItemStack> set){}
    static void collect(ServerPlayer p,List<Slot> slots,boolean accessories)throws ReflectiveOperationException{
        String prefix=accessories?"io.wispforest.accessories.api.":"top.theillusivec4.curios.api.";
        Object cap=Class.forName(prefix+(accessories?"AccessoriesCapability":"CuriosApi"))
            .getMethod(accessories?"get":"getCuriosInventory",LivingEntity.class).invoke(null,p);
        if(cap instanceof Optional<?> o)cap=o.orElseThrow();
        Class<?> api=Class.forName(prefix+(accessories?"AccessoriesCapability":"type.capability.ICuriosItemHandler"));
        Class<?> bag=Class.forName(prefix+(accessories?"AccessoriesContainer":"type.inventory.ICurioStacksHandler"));
        var map=(Map<?,?>)api.getMethod(accessories?"getContainers":"getCurios").invoke(cap);
        for(var entry:map.entrySet())for(String layer:new String[]{"","Cosmetic"}){
            Object obj=bag.getMethod("get"+layer+(accessories?"Accessories":"Stacks")).invoke(entry.getValue());
            String key=prefix+entry.getKey()+"."+layer+".";
            if(obj instanceof Container c)for(int i=0;i<c.getContainerSize();i++){
                int at=i;slots.add(new Slot(key+i,c.getItem(i).copy(),stack->c.setItem(at,stack)));
            }else if(obj instanceof IItemHandlerModifiable h)for(int i=0;i<h.getSlots();i++){
                int at=i;slots.add(new Slot(key+i,h.getStackInSlot(i).copy(),stack->h.setStackInSlot(at,stack)));
            }else throw new IllegalStateException("Unknown equipment handler");
        }
    }
    static boolean swap(ServerPlayer p,CompoundTag n,int from,int next){
        var slots=new ArrayList<Slot>();int changed=0;
        try{
            for(String mod:new String[]{"curios","accessories"})if(ModList.get().isLoaded(mod))collect(p,slots,mod.equals("accessories"));
            var saved=n.getCompound("extra"+from).copy();
            var incoming=n.getCompound("extra"+next).copy();
            for(var slot:slots){
                var stack=incoming.contains(slot.id)?ItemStack.parse(p.registryAccess(),incoming.get(slot.id)).orElseThrow():ItemStack.EMPTY;
                if(!slot.old.isEmpty())saved.put(slot.id,slot.old.save(p.registryAccess()));else saved.remove(slot.id);
                incoming.remove(slot.id);
                changed++;slot.set.accept(stack);
            }
            n.put("extra"+from,saved);n.put("extra"+next,incoming);
            return true;
        }catch(Exception|LinkageError failure){
            while(changed>0){var slot=slots.get(--changed);slot.set.accept(slot.old);}
            com.mojang.logging.LogUtils.getLogger().error("Equipment swap cancelled",failure);
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Two Worlds: equipment swap cancelled"),true);
            return false;
        }
    }
}

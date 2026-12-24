package com.oceancat.dolluniverse;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;

final class SalvageRecipe extends ShapelessRecipe {
    SalvageRecipe(CraftingBookCategory category){
        super("",category,new ItemStack(Items.LEATHER),
            NonNullList.of(Ingredient.EMPTY,Ingredient.of(DollUniverse.BASE.get())));
    }
    @Override public RecipeSerializer<?> getSerializer(){return DollUniverse.SALVAGE.get();}
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput in){
        var out=NonNullList.withSize(in.size(),ItemStack.EMPTY);
        for(int i=0;i<in.size();i++)
            if(in.getItem(i).is(DollUniverse.BASE.get())) out.set(i,new ItemStack(Items.WHITE_WOOL));
        return out;
    }
}

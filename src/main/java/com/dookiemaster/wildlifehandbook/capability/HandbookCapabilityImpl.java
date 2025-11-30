// Source code is decompiled from a .class file using FernFlower decompiler.
package com.dookiemaster.wildlifehandbook.capability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public class HandbookCapabilityImpl implements HandbookCapability {
   private final Set<ResourceLocation> unlocked = new HashSet();
   public static final Codec<HandbookCapabilityImpl> CODEC = RecordCodecBuilder.create((inst) -> {
      return inst.group(ResourceLocation.CODEC.listOf().fieldOf("unlocked").forGetter((h) -> {
         return new ArrayList(h.unlocked);
      })).apply(inst, (list) -> {
         HandbookCapabilityImpl h = new HandbookCapabilityImpl();
         h.replaceUnlocked(list);
         return h;
      });
   });
   public static final StreamCodec<FriendlyByteBuf, HandbookCapabilityImpl> STREAM_CODEC = StreamCodec.of((buf, h) -> {
      buf.writeVarInt(h.unlocked.size());
      Iterator var2 = h.unlocked.iterator();

      while(var2.hasNext()) {
         ResourceLocation id = (ResourceLocation)var2.next();
         buf.writeResourceLocation(id);
      }

   }, (buf) -> {
      int n = buf.readVarInt();
      ArrayList<ResourceLocation> list = new ArrayList(n);

      for(int i = 0; i < n; ++i) {
         list.add(buf.readResourceLocation());
      }

      HandbookCapabilityImpl h = new HandbookCapabilityImpl();
      h.replaceUnlocked(list);
      return h;
   });

   public HandbookCapabilityImpl() {
   }

   public void unlockMob(ResourceLocation id) {
      this.unlocked.add(id);
   }

   public boolean isUnlocked(ResourceLocation id) {
      return this.unlocked.contains(id);
   }

   public Set<ResourceLocation> getUnlockedMobs() {
      return Collections.unmodifiableSet(this.unlocked);
   }

   public void replaceUnlocked(Collection<ResourceLocation> ids) {
      this.unlocked.clear();
      this.unlocked.addAll(ids);
   }

        /** Return a deep copy */
    public HandbookCapabilityImpl copy() {
        HandbookCapabilityImpl h = new HandbookCapabilityImpl();
        h.replaceUnlocked(this.unlocked); // copies into the new set
        return h;
    }
}

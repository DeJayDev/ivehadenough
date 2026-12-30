package dev.dejay.ivehadenough.transfer;

import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Ported from JEI (mezz.jei.common.transfer.BasicRecipeTransferHandlerServer), MIT licensed.
 */
public final class RecipeTransfer {

	public record TransferOperation(int inventorySlotId, int craftingSlotId, int count) {}

	private static final Logger LOGGER = LogManager.getLogger();

	private RecipeTransfer() {
	}

	/**
	 * Called server-side to put the items in place and report whether the transfer was applied.
	 */
	public static boolean setItemsWithResult(
		Player player,
		List<TransferOperation> transferOperations,
		List<Slot> craftingSlots,
		List<Slot> inventorySlots,
		boolean maxTransfer,
		boolean requireCompleteSets
	) {
		if (!validateSlots(transferOperations, craftingSlots, inventorySlots)) {
			return false;
		}
		if (!canClearCraftingSlots(player, craftingSlots)) {
			return false;
		}

		List<RequiredTransfer> requiredTransfers = calculateRequiredTransfers(transferOperations, player);
		if (requiredTransfers == null) {
			return false;
		}

		// Transfer as many items as possible only if it has been explicitly requested by the implementation
		// and a max-transfer operation has been requested by the player.
		boolean transferAsCompleteSets = requireCompleteSets || !maxTransfer;

		Map<Slot, ItemStack> recipeSlotToTakenStacks = takeItemsFromInventory(
			player,
			requiredTransfers,
			craftingSlots,
			inventorySlots,
			transferAsCompleteSets,
			maxTransfer
		);

		if (recipeSlotToTakenStacks.isEmpty()) {
			LOGGER.error("Tried to transfer recipe but was unable to remove any items from the inventory.");
			return false;
		}

		List<ItemStack> clearedCraftingItems = clearCraftingGrid(craftingSlots, player);

		List<ItemStack> remainderItems = putItemsIntoCraftingGrid(recipeSlotToTakenStacks, requireCompleteSets);

		// put leftover items back into the inventory
		stowItems(player, inventorySlots, clearedCraftingItems);
		stowItems(player, inventorySlots, remainderItems);

		player.containerMenu.broadcastChanges();
		return true;
	}

	private static boolean validateSlots(
		Collection<TransferOperation> ops,
		Collection<Slot> craftingSlots,
		Collection<Slot> inventorySlots
	) {
		Set<Integer> inv = inventorySlots.stream().map(s -> s.index).collect(Collectors.toSet());
		Set<Integer> craft = craftingSlots.stream().map(s -> s.index).collect(Collectors.toSet());
		for (TransferOperation op : ops) {
			if (!craft.contains(op.craftingSlotId())) {
				LOGGER.error("Transfer destination slot {} is not a listed crafting slot", op.craftingSlotId());
				return false;
			}
			if (!inv.contains(op.inventorySlotId()) && !craft.contains(op.inventorySlotId())) {
				LOGGER.error("Transfer source slot {} is not a listed inventory or crafting slot", op.inventorySlotId());
				return false;
			}
		}
		if (inv.stream().anyMatch(craft::contains)) {
			LOGGER.error("Transfer request has slots that are both inventory and crafting slots");
			return false;
		}
		if (Stream.concat(craftingSlots.stream(), inventorySlots.stream()).anyMatch(Slot::isFake)) {
			LOGGER.error("Transfer request includes fake slots (recipe outputs)");
			return false;
		}
		return true;
	}

	private static boolean canClearCraftingSlots(Player player, List<Slot> craftingSlots) {
		for (Slot craftingSlot : craftingSlots) {
			ItemStack stack = craftingSlot.getItem();
			if (!stack.isEmpty() && (!craftingSlot.mayPickup(player) || !craftingSlot.mayPlace(stack))) {
				LOGGER.error(
					"Tried to transfer recipe but crafting slot {} contains an item that cannot be moved: {}",
					craftingSlot.index,
					stack
				);
				return false;
			}
		}
		return true;
	}

	private static int getSlotStackLimit(
		Map<Slot, ItemStack> recipeSlotToTakenStacks,
		boolean requireCompleteSets
	) {
		if (!requireCompleteSets) {
			return Integer.MAX_VALUE;
		}

		return recipeSlotToTakenStacks.entrySet().stream()
			.mapToInt(e -> {
				Slot craftingSlot = e.getKey();
				ItemStack transferItem = e.getValue();
				if (craftingSlot.mayPlace(transferItem)) {
					return craftingSlot.getMaxStackSize(transferItem);
				}
				return Integer.MAX_VALUE;
			})
			.min()
			.orElse(Integer.MAX_VALUE);
	}

	private static List<ItemStack> clearCraftingGrid(List<Slot> craftingSlots, Player player) {
		List<ItemStack> clearedCraftingItems = new ArrayList<>();
		for (Slot craftingSlot : craftingSlots) {
			if (!craftingSlot.mayPickup(player)) {
				continue;
			}

			ItemStack item = craftingSlot.getItem();
			if (!item.isEmpty() && craftingSlot.mayPlace(item)) {
				ItemStack craftingItem = craftingSlot.safeTake(Integer.MAX_VALUE, Integer.MAX_VALUE, player);
				clearedCraftingItems.add(craftingItem);
			}
		}
		return clearedCraftingItems;
	}

	private static List<ItemStack> putItemsIntoCraftingGrid(
		Map<Slot, ItemStack> recipeSlotToTakenStacks,
		boolean requireCompleteSets
	) {
		final int slotStackLimit = getSlotStackLimit(recipeSlotToTakenStacks, requireCompleteSets);
		List<ItemStack> remainderItems = new ArrayList<>();

		recipeSlotToTakenStacks.forEach((slot, stack) -> {
			ItemStack remainder = slot.safeInsert(stack, slotStackLimit);
			if (!remainder.isEmpty()) {
				remainderItems.add(remainder);
			}
		});

		return remainderItems;
	}

	@Nullable
	private static List<RequiredTransfer> calculateRequiredTransfers(List<TransferOperation> transferOperations, Player player) {
		List<RequiredTransfer> requiredTransfers = new ArrayList<>(transferOperations.size());
		Map<Slot, ItemStack> targetSlotStacks = new HashMap<>();
		for (TransferOperation transferOperation : transferOperations) {
			Slot recipeSlot = player.containerMenu.getSlot(transferOperation.craftingSlotId());
			Slot inventorySlot = player.containerMenu.getSlot(transferOperation.inventorySlotId());
			if (!inventorySlot.allowModification(player)) {
				LOGGER.error(
					"Tried to transfer recipe but was given an inventory slot that the player can't pickup from: {}",
					inventorySlot.index
				);
				return null;
			}
			final ItemStack slotStack = inventorySlot.getItem();
			if (slotStack.isEmpty()) {
				LOGGER.error(
					"Tried to transfer recipe but was given an empty inventory slot as an ingredient source: {}",
					inventorySlot.index
				);
				return null;
			}
			ItemStack stack = slotStack.copy();
			stack.setCount(transferOperation.count());
			if (!recipeSlot.mayPlace(stack)) {
				LOGGER.error(
					"Tried to transfer recipe but crafting slot {} does not accept ingredient: {}",
					recipeSlot.index,
					stack
				);
				return null;
			}
			ItemStack targetSlotStack = targetSlotStacks.putIfAbsent(recipeSlot, stack);
			if (targetSlotStack != null && !ItemStack.isSameItemSameComponents(targetSlotStack, stack)) {
				LOGGER.error(
					"Tried to transfer different ingredients into the same crafting slot {}: {} and {}",
					recipeSlot.index,
					targetSlotStack,
					stack
				);
				return null;
			}
			requiredTransfers.add(new RequiredTransfer(recipeSlot, inventorySlot, stack));
		}
		return requiredTransfers;
	}

	private static Map<Slot, ItemStack> takeItemsFromInventory(
		Player player,
		List<RequiredTransfer> requiredTransfers,
		List<Slot> craftingSlots,
		List<Slot> inventorySlots,
		boolean transferAsCompleteSets,
		boolean maxTransfer
	) {
		if (!maxTransfer) {
			return removeOneSetOfItemsFromInventory(
				player,
				requiredTransfers,
				craftingSlots,
				inventorySlots,
				transferAsCompleteSets
			);
		}

		List<RequiredTransfer> remainingRequiredTransfers = new ArrayList<>(requiredTransfers);
		final Map<Slot, ItemStack> recipeSlotToResult = new HashMap<>(requiredTransfers.size());
		while (true) {
			removeFullRecipeSlots(remainingRequiredTransfers, recipeSlotToResult);
			if (remainingRequiredTransfers.isEmpty()) {
				break;
			}

			final Map<Slot, ItemStack> foundItemsInSet = removeOneSetOfItemsFromInventory(
				player,
				remainingRequiredTransfers,
				craftingSlots,
				inventorySlots,
				transferAsCompleteSets
			);

			if (foundItemsInSet.isEmpty()) {
				break;
			}

			// Merge the contents of the temporary map with the result map.
			foundItemsInSet.forEach((slot, stack) -> merge(recipeSlotToResult, slot, stack));
		}

		return recipeSlotToResult;
	}

	private static void removeFullRecipeSlots(List<RequiredTransfer> requiredTransfers, Map<Slot, ItemStack> recipeSlotToResult) {
		Set<Slot> fullRecipeSlots = new HashSet<>();
		for (RequiredTransfer requiredTransfer : requiredTransfers) {
			Slot recipeSlot = requiredTransfer.recipeSlot;
			ItemStack resultStack = recipeSlotToResult.get(recipeSlot);
			if (resultStack == null) {
				continue;
			}
			int requiredCount = getRequiredCount(requiredTransfers, recipeSlot);
			int maxStackSize = Integer.MAX_VALUE;
			if (recipeSlot.mayPlace(resultStack)) {
				maxStackSize = recipeSlot.getMaxStackSize(resultStack);
			}
			if (resultStack.getCount() + requiredCount > maxStackSize) {
				fullRecipeSlots.add(recipeSlot);
			}
		}
		requiredTransfers.removeIf(requiredTransfer -> fullRecipeSlots.contains(requiredTransfer.recipeSlot));
	}

	private static int getRequiredCount(List<RequiredTransfer> requiredTransfers, Slot recipeSlot) {
		return requiredTransfers.stream()
			.filter(requiredTransfer -> requiredTransfer.recipeSlot == recipeSlot)
			.mapToInt(requiredTransfer -> requiredTransfer.stack.getCount())
			.sum();
	}

	private static Map<Slot, ItemStack> removeOneSetOfItemsFromInventory(
		Player player,
		List<RequiredTransfer> requiredTransfers,
		List<Slot> craftingSlots,
		List<Slot> inventorySlots,
		boolean transferAsCompleteSets
	) {
		final Map<Slot, ItemStack> originalSlotContents = new HashMap<>();

		// This map holds items found for each set iteration. Its contents are added to the result map
		// after each complete set iteration. If we are transferring as complete sets, this allows
		// us to simply ignore the map's contents when a complete set isn't found.
		final Map<Slot, ItemStack> foundItemsInSet = new HashMap<>(requiredTransfers.size());

		for (RequiredTransfer requiredTransfer : requiredTransfers) {
			final Slot recipeSlot = requiredTransfer.recipeSlot;
			final ItemStack requiredStack = requiredTransfer.stack;
			final Slot hint = requiredTransfer.hint;

			// Locate a slot that has what we need.
			final Slot sourceSlot = getSlotWithStack(player, requiredStack, craftingSlots, inventorySlots, hint)
				.orElse(null);
			if (sourceSlot == null) {
				if (!transferAsCompleteSets) {
					continue;
				}
				// Since the full set requirement wasn't satisfied, we need to roll back any
				// slot changes we've made during this set iteration.
				originalSlotContents.forEach(Slot::set);
				return Map.of();
			}

			// Keep a copy of the slot's original contents in case we need to roll back.
			originalSlotContents.putIfAbsent(sourceSlot, sourceSlot.getItem().copy());

			// Reduce the size of the found slot.
			ItemStack removedItemStack = sourceSlot.safeTake(requiredStack.getCount(), Integer.MAX_VALUE, player);
			merge(foundItemsInSet, recipeSlot, removedItemStack);
		}
		return foundItemsInSet;
	}

	private static void merge(Map<Slot, ItemStack> result, Slot slot, ItemStack itemStack) {
		ItemStack resultItemStack = result.putIfAbsent(slot, itemStack);
		if (resultItemStack != null) {
			assert ItemStack.isSameItemSameComponents(resultItemStack, itemStack);
			resultItemStack.grow(itemStack.getCount());
		}
	}

	private static Optional<Slot> getSlotWithStack(Player player, ItemStack stack, List<Slot> craftingSlots, List<Slot> inventorySlots, Slot hint) {
		if (isValidAndMatches(player, hint, stack)) {
			return Optional.of(hint);
		}
		return getSlotWithStack(player, craftingSlots, stack)
			.or(() -> getSlotWithStack(player, inventorySlots, stack));
	}

	private static void stowItems(Player player, List<Slot> inventorySlots, List<ItemStack> itemStacks) {
		for (ItemStack itemStack : itemStacks) {
			ItemStack remainder = stowItem(player, inventorySlots, itemStack);
			if (!remainder.isEmpty() && !player.getInventory().add(remainder)) {
				player.drop(remainder, false, Prediction.SERVER_ONLY);
			}
		}
	}

	private static ItemStack stowItem(Player player, Collection<Slot> slots, ItemStack stack) {
		if (stack.isEmpty()) {
			return ItemStack.EMPTY;
		}

		ItemStack remainder = stack.copy();

		// Add to existing stacks first
		for (Slot slot : slots) {
			if (!slot.mayPickup(player)) {
				continue;
			}
			final ItemStack inventoryStack = slot.getItem();
			if (!inventoryStack.isEmpty() && inventoryStack.isStackable()) {
				remainder = slot.safeInsert(remainder);
				if (remainder.isEmpty()) {
					return ItemStack.EMPTY;
				}
			}
		}

		// Try adding to empty slots
		for (Slot slot : slots) {
			if (slot.getItem().isEmpty()) {
				remainder = slot.safeInsert(remainder);
				if (remainder.isEmpty()) {
					return ItemStack.EMPTY;
				}
			}
		}

		return remainder;
	}

	private static Optional<Slot> getSlotWithStack(Player player, Collection<Slot> slots, ItemStack itemStack) {
		return slots.stream()
			.filter(slot -> isValidAndMatches(player, slot, itemStack))
			.findFirst();
	}

	private static boolean isValidAndMatches(Player player, Slot slot, ItemStack stack) {
		ItemStack containedStack = slot.getItem();
		return ItemStack.isSameItemSameComponents(stack, containedStack) &&
			containedStack.getCount() >= stack.getCount() &&
			slot.allowModification(player);
	}

	private record RequiredTransfer(Slot recipeSlot, Slot hint, ItemStack stack) {}
}

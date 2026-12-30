package dev.dejay.ivehadenough.network;

/** Every plugin channel JEI uses. Names are the packet type ids from mezz.jei.common.network.packets. */
public enum JeiChannel {
    // client -> server
    REQUEST_CHEAT_PERMISSION("request_cheat_permission"),
    GIVE_ITEM_STACK("give_item_stack"),
    DELETE_PLAYER_ITEM("delete_player_item"),
    SET_HOTBAR_ITEM_STACK("set_hotbar_item_stack"),
    RECIPE_TRANSFER("recipe_transfer"),
    RECIPE_TRANSFER_COUNTED("recipe_transfer_counted"),
    RECIPE_TRANSFER_WITH_RESULT("recipe_transfer_with_result"),
    RECIPE_TRANSFER_COUNTED_WITH_RESULT("recipe_transfer_counted_with_result"),
    // server -> client
    CHEAT_PERMISSION("cheat_permission"),
    RECIPE_TRANSFER_RESULT("recipe_transfer_result");

    private final String id;

    JeiChannel(String path) {
        this.id = "jei:" + path;
    }

    public String id() {
        return id;
    }
}

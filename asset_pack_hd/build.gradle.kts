plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("asset_pack_hd")
    dynamicDelivery {
        deliveryType.set("on-demand")
    }
}

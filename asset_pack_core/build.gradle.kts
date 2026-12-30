plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("asset_pack_core")
    dynamicDelivery {
        deliveryType.set("install-time")
    }
}

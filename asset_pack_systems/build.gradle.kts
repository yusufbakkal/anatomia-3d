plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("asset_pack_systems")
    dynamicDelivery {
        deliveryType.set("fast-follow")
    }
}

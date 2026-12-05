package com.example.model

/**
 * Verifies whether a connected or scanned Bluetooth device is a TVS EV (iQube),
 * TVS Petrol Scooter (Jupiter / NTorq), TVS Motorcycle (Apache / Raider / Ronin),
 * another brand's EV / Petrol vehicle / Car, or a generic non-vehicle Bluetooth device.
 */
object VehicleClassifier {

    fun classifyScanBadge(deviceName: String): Pair<Boolean, String> {
        val n = deviceName.lowercase()
        return when {
            n.contains("iqube") -> true to "TVS EV"
            n.contains("jupiter") || n.contains("ntorq") || n.contains("n-torq") -> true to "TVS PETROL"
            n.contains("apache") || n.contains("raider") || n.contains("ronin") || n.contains("rr310") ->
                true to "TVS BIKE"
            n.contains("tvs") || n.contains("smartx") -> true to "TVS"
            n.contains("ather") || n.contains("ola") || n.contains("chetak") || n.contains("vida") ->
                true to "EV SCOOTER"
            n.contains("activa") || n.contains("access") || n.contains("burgman") ||
                n.contains("vespa") || n.contains("fascino") || n.contains("aerox") ||
                n.contains("dio") || n.contains("destini") -> true to "SCOOTER"
            n.contains("royal enfield") || n.contains("pulsar") || n.contains("duke") ||
                n.contains("ktm") || n.contains("yamaha") || n.contains("hunter") ||
                n.contains("meteor") || n.contains("bullet") || n.contains("bike") -> true to "BIKE"
            n.contains("obd") || n.contains("elm327") || n.contains("car") ||
                n.contains("nexon") || n.contains("creta") || n.contains("swift") ||
                n.contains("maruti") || n.contains("tata") || n.contains("mahindra") -> true to "CAR / OBD"
            n.contains("scooter") || n.contains("cluster") -> true to "VEHICLE"
            else -> false to "BLE DEVICE"
        }
    }

    fun colorsForCategory(category: VehicleCategory): List<VehicleColorOption> = when (category) {
        VehicleCategory.TVS_IQUBE_EV -> listOf(
            VehicleColorOption("Titanium Grey Matte", 0xFF6B7785),
            VehicleColorOption("Pearl White", 0xFFEAEFF5),
            VehicleColorOption("Starlight Blue", 0xFF1D4ED8),
            VehicleColorOption("Copper Bronze Matte", 0xFFB86B35),
            VehicleColorOption("Walnut Brown", 0xFF6D4C41),
            VehicleColorOption("Coral Sand", 0xFFD97757)
        )
        VehicleCategory.TVS_JUPITER_PETROL -> listOf(
            VehicleColorOption("Dawn Blue Matte", 0xFF1E3A8A),
            VehicleColorOption("Galactic Copper", 0xFFB45309),
            VehicleColorOption("Titanium Grey", 0xFF64748B),
            VehicleColorOption("Starlight Blue", 0xFF2563EB),
            VehicleColorOption("Meteor Red", 0xFFDC2626),
            VehicleColorOption("Pearl White", 0xFFF1F5F9)
        )
        VehicleCategory.TVS_NTORQ_PETROL -> listOf(
            VehicleColorOption("Race Red Black", 0xFFEF4444),
            VehicleColorOption("Lightning Blue", 0xFF0284C7),
            VehicleColorOption("Stealth Black", 0xFF1E293B),
            VehicleColorOption("Neon Yellow", 0xFFEAB308),
            VehicleColorOption("Metallic Grey", 0xFF64748B)
        )
        VehicleCategory.TVS_APACHE_MOTORCYCLE -> listOf(
            VehicleColorOption("Racing Red", 0xFFDC2626),
            VehicleColorOption("Pearl White", 0xFFF1F5F9),
            VehicleColorOption("Matte Black", 0xFF1F2937),
            VehicleColorOption("Lightning Blue", 0xFF2563EB),
            VehicleColorOption("Fiery Yellow", 0xFFF59E0B)
        )
        VehicleCategory.OTHER_EV_SCOOTER -> listOf(
            VehicleColorOption("Space Grey", 0xFF475569),
            VehicleColorOption("Cosmic Black", 0xFF1E293B),
            VehicleColorOption("Glacier White", 0xFFE2E8F0),
            VehicleColorOption("Electric Cyan", 0xFF00C2D1),
            VehicleColorOption("Mint Green", 0xFF10B981)
        )
        VehicleCategory.OTHER_PETROL_SCOOTER -> listOf(
            VehicleColorOption("Metallic Silver", 0xFF94A3B8),
            VehicleColorOption("Pearl Blue", 0xFF2563EB),
            VehicleColorOption("Rebel Red", 0xFFDC2626),
            VehicleColorOption("Matte Axis Grey", 0xFF475569),
            VehicleColorOption("Pearl White", 0xFFF1F5F9)
        )
        VehicleCategory.OTHER_MOTORCYCLE -> listOf(
            VehicleColorOption("Stealth Black", 0xFF1E293B),
            VehicleColorOption("Crimson Red", 0xFFDC2626),
            VehicleColorOption("Racing Blue", 0xFF1D4ED8),
            VehicleColorOption("Gunmetal Grey", 0xFF52525B),
            VehicleColorOption("British Green", 0xFF15803D)
        )
        VehicleCategory.CAR_VEHICLE -> listOf(
            VehicleColorOption("Metallic Silver", 0xFF94A3B8),
            VehicleColorOption("Obsidian Black", 0xFF1E293B),
            VehicleColorOption("Pearl White", 0xFFF1F5F9),
            VehicleColorOption("Deep Ocean Blue", 0xFF1D4ED8),
            VehicleColorOption("Crimson Red", 0xFFDC2626)
        )
        VehicleCategory.GENERIC_BLE_DEVICE -> listOf(
            VehicleColorOption("Graphite Slate", 0xFF475569),
            VehicleColorOption("Electric Cyan", 0xFF06B6D4),
            VehicleColorOption("Obsidian Black", 0xFF1E293B),
            VehicleColorOption("Silver Mist", 0xFF94A3B8)
        )
    }

    fun classify(
        connectionState: BleConnectionState,
        connectedDeviceName: String?,
        pairedDeviceName: String?,
        deviceInfo: ScooterDeviceInfo,
        hasTvsSmartXonnectService: Boolean = false,
        manualCategoryOverrideKey: String,
        selectedColorName: String
    ): DetectedVehicleProfile {
        val rawName = when {
            connectionState == BleConnectionState.CONNECTED ||
                connectionState == BleConnectionState.CONNECTING ->
                deviceInfo.deviceName?.takeIf { it.isNotBlank() }
                    ?: connectedDeviceName?.takeIf { it.isNotBlank() }
                    ?: pairedDeviceName?.takeIf { it.isNotBlank() }
            else -> pairedDeviceName?.takeIf { it.isNotBlank() }
        }

        val combinedSignature = listOfNotNull(
            rawName,
            deviceInfo.manufacturer,
            deviceInfo.modelNumber,
            deviceInfo.hardwareVersion
        ).joinToString(" ").lowercase()

        val manualCategory = VehicleCategory.fromKey(manualCategoryOverrideKey)
        val autoCategory = detectAutoCategory(
            signature = combinedSignature,
            hasConnectedDevice = !rawName.isNullOrBlank(),
            hasTvsSmartXonnectService = hasTvsSmartXonnectService
        )
        val effectiveCategory = manualCategory ?: autoCategory

        val isConnected = connectionState == BleConnectionState.CONNECTED
        val displayTitle = when {
            manualCategory != null -> manualCategory.displayTitle
            effectiveCategory == VehicleCategory.GENERIC_BLE_DEVICE && !rawName.isNullOrBlank() -> rawName
            !rawName.isNullOrBlank() && effectiveCategory.isVehicle -> {
                if (effectiveCategory.displayTitle.lowercase().contains(rawName.lowercase())) {
                    effectiveCategory.displayTitle
                } else {
                    "${effectiveCategory.displayTitle} ($rawName)"
                }
            }
            else -> effectiveCategory.displayTitle
        }

        val detectedBrand = deviceInfo.manufacturer?.takeIf { it.isNotBlank() }
            ?: if (hasTvsSmartXonnectService) "TVS Motor" else null
            ?: detectBrandFromText(combinedSignature)
            ?: effectiveCategory.brand

        val (verificationLabel, verificationDetail) = buildVerificationCopy(
            category = effectiveCategory,
            isConnected = isConnected,
            isManualOverride = manualCategory != null,
            hasTvsSmartXonnectService = hasTvsSmartXonnectService,
            rawName = rawName,
            manufacturer = deviceInfo.manufacturer
        )

        val specText = buildString {
            append(effectiveCategory.defaultSpec)
            deviceInfo.modelNumber?.takeIf { it.isNotBlank() }?.let {
                append(" • Model ")
                append(it)
            }
        }

        val colors = colorsForCategory(effectiveCategory)
        val matchedColor = colors.firstOrNull {
            it.name.equals(selectedColorName, ignoreCase = true)
        } ?: colors.first()

        return DetectedVehicleProfile(
            category = effectiveCategory,
            displayTitle = displayTitle,
            brand = detectedBrand,
            powertrain = effectiveCategory.powertrain,
            isVerifiedTvs = effectiveCategory.isTvs || hasTvsSmartXonnectService,
            isVerifiedVehicle = effectiveCategory.isVehicle || hasTvsSmartXonnectService,
            verificationLabel = verificationLabel,
            verificationDetail = verificationDetail,
            tankOrBatterySpec = specText,
            tankCapacityLitres = effectiveCategory.tankCapacityLitres,
            availableColors = colors,
            selectedColorName = matchedColor.name,
            selectedColorHex = matchedColor.hexColor,
            isManualOverride = manualCategory != null
        )
    }

    private fun detectAutoCategory(
        signature: String,
        hasConnectedDevice: Boolean,
        hasTvsSmartXonnectService: Boolean
    ): VehicleCategory {
        if (!hasConnectedDevice && signature.isBlank() && !hasTvsSmartXonnectService) {
            return VehicleCategory.TVS_IQUBE_EV
        }
        return when {
            signature.contains("jupiter") -> VehicleCategory.TVS_JUPITER_PETROL
            signature.contains("ntorq") || signature.contains("n-torq") -> VehicleCategory.TVS_NTORQ_PETROL
            signature.contains("apache") || signature.contains("raider") ||
                signature.contains("ronin") || signature.contains("rr310") ||
                signature.contains("rtr") -> VehicleCategory.TVS_APACHE_MOTORCYCLE
            signature.contains("iqube") -> VehicleCategory.TVS_IQUBE_EV
            hasTvsSmartXonnectService || signature.contains("tvs") || signature.contains("smartx") -> {
                if (signature.contains("petrol") || signature.contains("ice") || signature.contains("125")) {
                    VehicleCategory.TVS_JUPITER_PETROL
                } else {
                    VehicleCategory.TVS_IQUBE_EV
                }
            }
            signature.contains("ather") || signature.contains("ola") ||
                signature.contains("chetak") || signature.contains("vida") ||
                signature.contains("simple one") || signature.contains("ev") ->
                VehicleCategory.OTHER_EV_SCOOTER
            signature.contains("activa") || signature.contains("access") ||
                signature.contains("burgman") || signature.contains("dio") ||
                signature.contains("destini") || signature.contains("pleasure") ||
                signature.contains("fascino") || signature.contains("rayzr") ||
                signature.contains("vespa") || signature.contains("aerox") ||
                signature.contains("scooter") -> VehicleCategory.OTHER_PETROL_SCOOTER
            signature.contains("royal enfield") || signature.contains("re-") ||
                signature.contains("hunter") || signature.contains("meteor") ||
                signature.contains("classic 350") || signature.contains("bullet") ||
                signature.contains("pulsar") || signature.contains("ktm") ||
                signature.contains("duke") || signature.contains("yamaha") ||
                signature.contains("mt15") || signature.contains("r15") ||
                signature.contains("splendor") || signature.contains("honda cb") ||
                signature.contains("bike") || signature.contains("moto") ->
                VehicleCategory.OTHER_MOTORCYCLE
            signature.contains("obd") || signature.contains("elm327") ||
                signature.contains("car") || signature.contains("suzuki") ||
                signature.contains("maruti") || signature.contains("tata") ||
                signature.contains("mahindra") || signature.contains("hyundai") ||
                signature.contains("kia") || signature.contains("toyota") ||
                signature.contains("nexon") || signature.contains("creta") ||
                signature.contains("swift") -> VehicleCategory.CAR_VEHICLE
            else -> VehicleCategory.GENERIC_BLE_DEVICE
        }
    }

    private fun detectBrandFromText(signature: String): String? = when {
        signature.contains("tvs") || signature.contains("iqube") ||
            signature.contains("jupiter") || signature.contains("ntorq") ||
            signature.contains("apache") || signature.contains("raider") -> "TVS Motor"
        signature.contains("ather") -> "Ather Energy"
        signature.contains("ola") -> "Ola Electric"
        signature.contains("chetak") || signature.contains("pulsar") -> "Bajaj Auto"
        signature.contains("activa") || signature.contains("dio") || signature.contains("honda") -> "Honda"
        signature.contains("access") || signature.contains("burgman") || signature.contains("suzuki") -> "Suzuki"
        signature.contains("royal enfield") || signature.contains("hunter") || signature.contains("meteor") -> "Royal Enfield"
        signature.contains("yamaha") || signature.contains("fascino") || signature.contains("aerox") -> "Yamaha"
        signature.contains("hero") || signature.contains("vida") || signature.contains("destini") -> "Hero MotoCorp"
        signature.contains("tata") || signature.contains("nexon") -> "Tata Motors"
        signature.contains("mahindra") -> "Mahindra"
        signature.contains("hyundai") || signature.contains("creta") -> "Hyundai"
        signature.contains("samsung") || signature.contains("galaxy") -> "Samsung"
        signature.contains("apple") || signature.contains("airpods") -> "Apple"
        signature.contains("jbl") -> "JBL"
        signature.contains("boat") -> "boAt"
        signature.contains("oneplus") -> "OnePlus"
        signature.contains("xiaomi") || signature.contains("redmi") || signature.contains("mi ") -> "Xiaomi"
        else -> null
    }

    private fun buildVerificationCopy(
        category: VehicleCategory,
        isConnected: Boolean,
        isManualOverride: Boolean,
        hasTvsSmartXonnectService: Boolean,
        rawName: String?,
        manufacturer: String?
    ): Pair<String, String> {
        if (!isConnected && rawName.isNullOrBlank()) {
            return "READY TO VERIFY" to "Connect via Bluetooth to auto-verify TVS, other vehicles, or any BLE device"
        }
        val mfgNote = manufacturer?.takeIf { it.isNotBlank() }?.let { " • Mfg: $it" } ?: ""
        val gattNote = if (hasTvsSmartXonnectService) " • SmartXonnect GATT" else ""
        val overrideNote = if (isManualOverride) " (Manual Profile)" else ""
        return when {
            (category.isTvs || hasTvsSmartXonnectService) && category.powertrain == PowertrainType.ELECTRIC ->
                "VERIFIED TVS EV" to "TVS SmartXonnect Electric cluster matched$gattNote$mfgNote$overrideNote"
            (category.isTvs || hasTvsSmartXonnectService) && category.powertrain == PowertrainType.PETROL ->
                "VERIFIED TVS PETROL" to "TVS SmartXonnect petrol vehicle detected$gattNote$mfgNote$overrideNote"
            category.isVehicle && category.powertrain == PowertrainType.ELECTRIC ->
                "VERIFIED EV VEHICLE" to "Non-TVS electric vehicle detected$mfgNote$overrideNote"
            category.isVehicle && category.powertrain == PowertrainType.PETROL ->
                "VERIFIED PETROL VEHICLE" to "Non-TVS petrol vehicle detected$mfgNote$overrideNote"
            else ->
                "OTHER BLE DEVICE" to "Not a TVS vehicle — showing all collected BLE specs & GATT details$mfgNote"
        }
    }
}

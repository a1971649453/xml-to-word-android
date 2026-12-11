plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // Only Apache POI core (POIFS + Ole10Native), intentionally avoiding heavy poi-ooxml/xmlbeans.
    implementation("org.apache.poi:poi:5.2.5")
    implementation("org.apache.logging.log4j:log4j-api:2.23.1")

    testImplementation("junit:junit:4.13.2")
}

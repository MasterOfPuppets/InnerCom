package com.innercom.core.domain.identity

/**
 * Word lists for generated device names. Names are user data shared with other devices,
 * so they are intentionally not localized: every peer must see the same name.
 */
internal object NameWords {

    val ADJECTIVES = listOf(
        "Bold", "Bouncy", "Brave", "Breezy", "Cheerful", "Chirpy", "Clever", "Cosmic", "Cozy",
        "Crafty", "Daring", "Dazzling", "Dreamy", "Eager", "Electric", "Fancy", "Fearless",
        "Fluffy", "Funky", "Fuzzy", "Gentle", "Giddy", "Groovy", "Happy", "Jazzy", "Jolly",
        "Keen", "Lucky", "Mellow", "Merry", "Mighty", "Nimble", "Noble", "Peaceful", "Peppy",
        "Playful", "Plucky", "Proud", "Quirky", "Radiant", "Sassy", "Silly", "Sleepy", "Snappy",
        "Sneaky", "Sparkling", "Speedy", "Spunky", "Stellar", "Sturdy", "Sunny", "Swift",
        "Thrifty", "Tidy", "Upbeat", "Vibrant", "Wise", "Witty", "Zany", "Zesty",
    )

    /** Pioneers of radio, telecommunications and science. */
    val PIONEERS = listOf(
        "Ampere", "Armstrong", "Babbage", "Bell", "Bohr", "Bose", "Braun", "Coutinho", "Curie",
        "Darwin", "Doppler", "Edison", "Einstein", "Euler", "Faraday", "Fessenden", "Feynman",
        "Fourier", "Franklin", "Galileo", "Gauss", "Goodall", "Gross", "Gusmao", "Hamilton",
        "Hawking", "Hertz", "Hopper", "Johnson", "Joule", "Kelvin", "Kepler", "Lamarr",
        "Lovelace", "Marconi", "Maxwell", "Meitner", "Moniz", "Morse", "Newton", "Noether",
        "Nunes", "Nyquist", "Ohm", "Pascal", "Pasteur", "Planck", "Popov", "Ramanujan", "Ride",
        "Sagan", "Shannon", "Tesla", "Turing", "Volta", "Watt",
    )
}

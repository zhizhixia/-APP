package cn.xzh.thermalassistant.calculation

// Generated from NIST SRD 60 machine-readable tables. Do not edit manually.
internal object NistThermocoupleCoefficients {
    val byType: Map<ThermocoupleType, List<ThermocouplePolynomialRange>> = mapOf(
        ThermocoupleType.B to listOf(
            ThermocouplePolynomialRange(
                minimumCelsius = 0.0,
                maximumCelsius = 630.615,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    -0.246508183460e-03,
                    0.590404211710e-05,
                    -0.132579316360e-08,
                    0.156682919010e-11,
                    -0.169445292400e-14,
                    0.629903470940e-18,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 630.615,
                maximumCelsius = 1820.0,
                coefficients = doubleArrayOf(
                    -0.389381686210e+01,
                    0.285717474700e-01,
                    -0.848851047850e-04,
                    0.157852801640e-06,
                    -0.168353448640e-09,
                    0.111097940130e-12,
                    -0.445154310330e-16,
                    0.989756408210e-20,
                    -0.937913302890e-24,
                ),
            ),
        ), // SHA-256: 6395190D2A532241CD873265DC03F8EF88D381B2654B981D24DDAEEF38F18C6B
        ThermocoupleType.E to listOf(
            ThermocouplePolynomialRange(
                minimumCelsius = -270.0,
                maximumCelsius = 0.0,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.586655087080e-01,
                    0.454109771240e-04,
                    -0.779980486860e-06,
                    -0.258001608430e-07,
                    -0.594525830570e-09,
                    -0.932140586670e-11,
                    -0.102876055340e-12,
                    -0.803701236210e-15,
                    -0.439794973910e-17,
                    -0.164147763550e-19,
                    -0.396736195160e-22,
                    -0.558273287210e-25,
                    -0.346578420130e-28,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 0.0,
                maximumCelsius = 1000.0,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.586655087100e-01,
                    0.450322755820e-04,
                    0.289084072120e-07,
                    -0.330568966520e-09,
                    0.650244032700e-12,
                    -0.191974955040e-15,
                    -0.125366004970e-17,
                    0.214892175690e-20,
                    -0.143880417820e-23,
                    0.359608994810e-27,
                ),
            ),
        ), // SHA-256: 05C845DB38F635ACF3C2FD3769962221CAD3689278E7A43D59503086AA58AAE1
        ThermocoupleType.J to listOf(
            ThermocouplePolynomialRange(
                minimumCelsius = -210.0,
                maximumCelsius = 760.0,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.503811878150e-01,
                    0.304758369300e-04,
                    -0.856810657200e-07,
                    0.132281952950e-09,
                    -0.170529583370e-12,
                    0.209480906970e-15,
                    -0.125383953360e-18,
                    0.156317256970e-22,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 760.0,
                maximumCelsius = 1200.0,
                coefficients = doubleArrayOf(
                    0.296456256810e+03,
                    -0.149761277860e+01,
                    0.317871039240e-02,
                    -0.318476867010e-05,
                    0.157208190040e-08,
                    -0.306913690560e-12,
                ),
            ),
        ), // SHA-256: 4D03A5776C8803E33302F9E9F5ADA722526D56556BAE40C5B937FFF5402D3CF4
        ThermocoupleType.K to listOf(
            ThermocouplePolynomialRange(
                minimumCelsius = -270.0,
                maximumCelsius = 0.0,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.394501280250e-01,
                    0.236223735980e-04,
                    -0.328589067840e-06,
                    -0.499048287770e-08,
                    -0.675090591730e-10,
                    -0.574103274280e-12,
                    -0.310888728940e-14,
                    -0.104516093650e-16,
                    -0.198892668780e-19,
                    -0.163226974860e-22,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 0.0,
                maximumCelsius = 1372.0,
                coefficients = doubleArrayOf(
                    -0.176004136860e-01,
                    0.389212049750e-01,
                    0.185587700320e-04,
                    -0.994575928740e-07,
                    0.318409457190e-09,
                    -0.560728448890e-12,
                    0.560750590590e-15,
                    -0.320207200030e-18,
                    0.971511471520e-22,
                    -0.121047212750e-25,
                ),
                exponential = ThermocoupleExponentialTerm(
                    amplitude = 0.118597600000e+00,
                    exponentFactor = -0.118343200000e-03,
                    centerCelsius = 0.126968600000e+03,
                ),
            ),
        ), // SHA-256: 68C0A67147AA0B360B4349D4BB88BCA2D6D83335CAAC15A6E124B1B955A40F03
        ThermocoupleType.N to listOf(
            ThermocouplePolynomialRange(
                minimumCelsius = -270.0,
                maximumCelsius = 0.0,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.261591059620e-01,
                    0.109574842280e-04,
                    -0.938411115540e-07,
                    -0.464120397590e-10,
                    -0.263033577160e-11,
                    -0.226534380030e-13,
                    -0.760893007910e-16,
                    -0.934196678350e-19,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 0.0,
                maximumCelsius = 1300.0,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.259293946010e-01,
                    0.157101418800e-04,
                    0.438256272370e-07,
                    -0.252611697940e-09,
                    0.643118193390e-12,
                    -0.100634715190e-14,
                    0.997453389920e-18,
                    -0.608632456070e-21,
                    0.208492293390e-24,
                    -0.306821961510e-28,
                ),
            ),
        ), // SHA-256: 1F379812DE2173FF4BA97B65DE3FAE7AD47030DF06F20FCBBE9A7E8B6E006CE7
        ThermocoupleType.R to listOf(
            ThermocouplePolynomialRange(
                minimumCelsius = -50.0,
                maximumCelsius = 1064.18,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.528961729765e-02,
                    0.139166589782e-04,
                    -0.238855693017e-07,
                    0.356916001063e-10,
                    -0.462347666298e-13,
                    0.500777441034e-16,
                    -0.373105886191e-19,
                    0.157716482367e-22,
                    -0.281038625251e-26,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 1064.18,
                maximumCelsius = 1664.5,
                coefficients = doubleArrayOf(
                    0.295157925316e+01,
                    -0.252061251332e-02,
                    0.159564501865e-04,
                    -0.764085947576e-08,
                    0.205305291024e-11,
                    -0.293359668173e-15,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 1664.5,
                maximumCelsius = 1768.1,
                coefficients = doubleArrayOf(
                    0.152232118209e+03,
                    -0.268819888545e+00,
                    0.171280280471e-03,
                    -0.345895706453e-07,
                    -0.934633971046e-14,
                ),
            ),
        ), // SHA-256: 5BCBAAEF38721C6B23BC280FA1AF1B1038EB7E45EF6B8C5AC3B8EEFE0F938594
        ThermocoupleType.S to listOf(
            ThermocouplePolynomialRange(
                minimumCelsius = -50.0,
                maximumCelsius = 1064.18,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.540313308631e-02,
                    0.125934289740e-04,
                    -0.232477968689e-07,
                    0.322028823036e-10,
                    -0.331465196389e-13,
                    0.255744251786e-16,
                    -0.125068871393e-19,
                    0.271443176145e-23,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 1064.18,
                maximumCelsius = 1664.5,
                coefficients = doubleArrayOf(
                    0.132900444085e+01,
                    0.334509311344e-02,
                    0.654805192818e-05,
                    -0.164856259209e-08,
                    0.129989605174e-13,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 1664.5,
                maximumCelsius = 1768.1,
                coefficients = doubleArrayOf(
                    0.146628232636e+03,
                    -0.258430516752e+00,
                    0.163693574641e-03,
                    -0.330439046987e-07,
                    -0.943223690612e-14,
                ),
            ),
        ), // SHA-256: 1A0948D856702CDF30AAE89F65C477C388E1164F7427FF388300D1C4A16E10C6
        ThermocoupleType.T to listOf(
            ThermocouplePolynomialRange(
                minimumCelsius = -270.0,
                maximumCelsius = 0.0,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.387481063640e-01,
                    0.441944343470e-04,
                    0.118443231050e-06,
                    0.200329735540e-07,
                    0.901380195590e-09,
                    0.226511565930e-10,
                    0.360711542050e-12,
                    0.384939398830e-14,
                    0.282135219250e-16,
                    0.142515947790e-18,
                    0.487686622860e-21,
                    0.107955392700e-23,
                    0.139450270620e-26,
                    0.797951539270e-30,
                ),
            ),
            ThermocouplePolynomialRange(
                minimumCelsius = 0.0,
                maximumCelsius = 400.0,
                coefficients = doubleArrayOf(
                    0.000000000000e+00,
                    0.387481063640e-01,
                    0.332922278800e-04,
                    0.206182434040e-06,
                    -0.218822568460e-08,
                    0.109968809280e-10,
                    -0.308157587720e-13,
                    0.454791352900e-16,
                    -0.275129016730e-19,
                ),
            ),
        ), // SHA-256: A6EC77F4203279609EE75A5CEC5C681C898A80E0025CA861D2463E0F3684BD0D
    )
}

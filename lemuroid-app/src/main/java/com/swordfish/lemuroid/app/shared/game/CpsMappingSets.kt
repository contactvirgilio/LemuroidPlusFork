package com.swordfish.lemuroid.app.shared.game

/**
 * Every CPS1 and CPS3 ROM set and clone in FBNeo (d_cps1.cpp / d_cps3.cpp, from the FBNeo arcade DAT),
 * so button mapping gives them their own system like CPS2 (owner, 2026-11-28).
 */
object CpsMappingSets {
    private val cps1 =
        setOf(
            "1941", "1941j", "1941r1", "1941u", "3wonders", "3wondersb", "3wondersh", "3wondersha", "3wondersr1",
            "3wondersu", "area88", "area88r", "captc1v4", "captcm2y", "captcmcr", "captcmdw", "captcmjy",
            "captcmjyb", "captcmmy", "captcmsc", "captcmsh", "captcmwx", "captcmzs", "captcmzt", "captcomm",
            "captcommb", "captcommb2", "captcommb3", "captcommc", "captcommj", "captcommjr1", "captcommr1",
            "captcommu", "captre", "cawing", "cawingb2", "cawingbl", "cawingj", "cawingjr", "cawingr1", "cawingu",
            "cawingur1", "chikij", "cps1demo", "cps1frog", "cworld2j", "cworld2ja", "cworld2jb", "daimakai",
            "daimakaib", "daimakaiknight", "daimakaimaiden", "daimakair", "dino", "dino1v3", "dino3j", "dinoa",
            "dinods", "dinodw", "dinoeh", "dinofw", "dinoh", "dinohc", "dinohunt", "dinoj", "dinojd", "dinojj",
            "dinokr", "dinoly", "dinopic", "dinopic2", "dinopic3", "dinopic4", "dinopic5", "dinoplus", "dinore",
            "dinosdj", "dinosj", "dinoss", "dinosyn", "dinot", "dinotj", "dinotpic", "dinotw", "dinou", "dinowj",
            "dinoxz", "dinoyz", "dynwar", "dynwara", "dynwarj", "dynwarjr", "fcrash", "ffigh1v2", "ffight",
            "ffighta", "ffightae", "ffightaemgc", "ffightbl", "ffightbla", "ffightdw", "ffightfw", "ffightj",
            "ffightj1", "ffightj2", "ffightj3", "ffightj4", "ffightjh", "ffightjs01", "ffightu", "ffightu1",
            "ffightu2", "ffightua", "ffightub", "ffightuc", "ffightus01", "forgottn", "forgottna", "forgottnj",
            "forgottnu", "forgottnua", "forgottnuaa", "forgottnuc", "forgottnue", "ganbare", "ghouls",
            "ghoulsknight", "ghoulsmaiden", "ghoulsu", "ghoulsuknight", "ghoulsumaiden", "gulunpa", "jurassic99",
            "knightct", "knights", "knightsb", "knightsb2", "knightsb3", "knightsb4", "knightsb5", "knightsc",
            "knightsh", "knightsh2", "knightsj", "knightsja", "knightsp", "knightsu", "kod", "kod1v3", "kodb",
            "kodbs", "kodda", "koddw", "kodh", "kodj", "kodja", "kodly", "kodlys", "kodr1", "kodr2", "kodsr", "kodu",
            "kodyh", "lostwrld", "lostwrldo", "mbomberj", "mbombrd", "mbombrdj", "megaman", "megamana", "mercs",
            "mercsc", "mercsj", "mercsu", "mercsur1", "mpumpkin", "msword", "mswordj", "mswordr1", "mswordu",
            "mtwins", "mtwinsb", "nemo", "nemoj", "nemoja", "nemor1", "pang3", "pang3b", "pang3b2", "pang3b3",
            "pang3b4", "pang3b5", "pang3b6", "pang3b7", "pang3j", "pang3r1", "pang3r1a", "pnickj", "pokonyan",
            "punipic", "punipic2", "punipic3", "punishbs", "punishdw", "punisher", "punisherb", "punisherbz",
            "punisherh", "punisherj", "punisheru", "punishfw", "punishhr", "punishly", "punishpf", "qad", "qadjr",
            "qtono2j", "rockmanj", "sf2", "sf2acc", "sf2acca", "sf2accp2", "sf2amf", "sf2amf10", "sf2amf11",
            "sf2amf12", "sf2amf13", "sf2amf14", "sf2amf2", "sf2amf3", "sf2amf4", "sf2amf5", "sf2amf6", "sf2amf7",
            "sf2amf8", "sf2amf9", "sf2b", "sf2b2", "sf2b3", "sf2b4", "sf2b5", "sf2bhh", "sf2bs", "sf2ce", "sf2ceb",
            "sf2ceb2", "sf2ceb3", "sf2ceb4", "sf2ceb5", "sf2ceblp", "sf2cebltw", "sf2cebr", "sf2ceda", "sf2ceea",
            "sf2ceeab2", "sf2ceeab3", "sf2ceeabl", "sf2ceec", "sf2ceja", "sf2cejab2", "sf2cejabl", "sf2cejb",
            "sf2cejc", "sf2cems6a", "sf2cet", "sf2ceua", "sf2ceuab2", "sf2ceuab3", "sf2ceuab4", "sf2ceuab5",
            "sf2ceuab6", "sf2ceuab7", "sf2ceuab8", "sf2ceuab9", "sf2ceuabl", "sf2ceub", "sf2ceuc", "sf2ceucbl",
            "sf2ceupl", "sf2cre", "sf2dkot2", "sf2dongb", "sf2ea", "sf2eb", "sf2ebbl", "sf2ebbl2", "sf2ebbl3",
            "sf2ebbl4", "sf2ed", "sf2ee", "sf2ef", "sf2em", "sf2en", "sf2gm", "sf2hf", "sf2hfj", "sf2hfjb",
            "sf2hfjb2", "sf2hfsce", "sf2hfu", "sf2j", "sf2j17", "sf2ja", "sf2jc", "sf2jf", "sf2jh", "sf2jl",
            "sf2jla", "sf2koryu", "sf2koryu2", "sf2koryu3", "sf2level", "sf2ly", "sf2md", "sf2mdt", "sf2mdta",
            "sf2mdtb", "sf2mdtc", "sf2mega", "sf2mega2", "sf2mix", "sf2mkot", "sf2mkot2", "sf2pp", "sf2qp1",
            "sf2qp2", "sf2rb", "sf2rb2", "sf2rb3", "sf2rb4", "sf2rb5", "sf2rb6", "sf2re", "sf2red", "sf2red2",
            "sf2reda", "sf2redp2", "sf2rk", "sf2rk2", "sf2rules", "sf2sl73a", "sf2stt", "sf2thndr", "sf2thndr2",
            "sf2tlona", "sf2tlonb", "sf2tlonc", "sf2ua", "sf2ub", "sf2uc", "sf2ud", "sf2ue", "sf2uf", "sf2ug",
            "sf2uh", "sf2ui", "sf2uk", "sf2um", "sf2v004", "sf2v0042", "sf2v0043", "sf2yyc", "sf2yyc2", "sfach",
            "sfzbch", "sfzch", "sfzcha", "sgyxz", "sgyxza", "sgyxzb", "slammast", "slammastu", "slampic", "slampic2",
            "strider", "striderfix", "striderj", "striderjr", "striderjs01", "striderua", "strideruc", "striderus01",
            "unsquad", "varth", "varthb", "varthb2", "varthb3", "varthj", "varthjr", "varthr1", "varthu", "willow",
            "willowbr", "willowj", "willowu", "willowuo", "wof", "wof1v3", "wof1v3p", "wofa", "wofabl", "wofabla",
            "wofah", "wofaha", "wofahb", "wofc", "wofch", "wofchdx", "wofchp", "wofdr", "wofdr20", "wofhfh", "wofj",
            "wofjh", "wofkm3", "wofmws", "wofmz1v3", "wofpic", "wofr1", "wofr1bl", "wofsc", "wofsgzb", "wofsj",
            "wofsja", "wofsjb", "wofsjs", "wofsjsa", "wofsjsb", "wofsm", "wofssj", "wofssja", "wofu", "wofwjq",
            "wofwp", "wofzl", "wonder3",
        )

    private val cps3 =
        setOf(
            "jojo", "jojoa", "jojoar1", "jojoar2", "jojoba", "jojobajr1", "jojobajr2", "jojoban", "jojobaner1",
            "jojobaner2", "jojobanr1", "jojobanr2", "jojobanrb", "jojobar1", "jojobar2", "jojoj", "jojojr1",
            "jojojr2", "jojon", "jojonr1", "jojonr2", "jojor1", "jojor2", "jojou", "jojour1", "jojour2", "redearth",
            "redearthn", "redearthnr1", "redearthr1", "sfiii", "sfiii2", "sfiii2a", "sfiii2bh", "sfiii2h", "sfiii2j",
            "sfiii2n", "sfiii3", "sfiii3bh", "sfiii3j", "sfiii3jr1", "sfiii3n", "sfiii3na", "sfiii3nar1",
            "sfiii3nr1", "sfiii3p", "sfiii3r1", "sfiii3tag", "sfiii3tag6p", "sfiii3th", "sfiii3u", "sfiii3ur1",
            "sfiii3ws", "sfiii4fs", "sfiii4n", "sfiiia", "sfiiibh", "sfiiih", "sfiiij", "sfiiin", "sfiiina",
            "sfiiiu", "warzard", "warzardr1",
        )

    private fun base(romFileName: String) = romFileName.substringBeforeLast('.').lowercase()

    fun isCps1(romFileName: String): Boolean = base(romFileName) in cps1

    fun isCps3(romFileName: String): Boolean = base(romFileName) in cps3
}

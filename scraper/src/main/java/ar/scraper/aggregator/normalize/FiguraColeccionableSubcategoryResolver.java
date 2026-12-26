package ar.scraper.aggregator.normalize;

import java.util.Map;

final class FiguraColeccionableSubcategoryResolver {

    private static final String VOCABULARIO =
        "fc|Model Kit| | model kit , gunpla , sd gundam , entry grade , action base , figure rise , ultimagear , real grade , plastic model , option parts set , 1 144 , 1 100 , chopper robo , mobile suit | peluche , plush , building , buildable , minico;" +
        "fc|Amiibo| amiibo || peluche , plush;" +
        "fc|Blind Box y Miniatura| re-ment , rement , gashapon , gashapones , mystery mini , figura mystery , pop mart , playful , labubu , parade || peluche , plush , token;" +
        "fc|Blind Box y Miniatura| bandai , banpresto , disney , demon slayer , sanrio , chiikawa , stranger things , jujutsu , final fantasy , saint seiya , family guy , kirby , hatsune , kidrobot , super street , sonic , haikyu , one piece , pokemon | blind box , caja individual , blind | peluche , plush , token;" +
        "fc|Estatua y Diorama| iron studios , estatua , statue | estatua , statue , minico , diorama , art scale , 1/10 , 1/4 , 1/20 | peluche , plush , minico;" +
        "fc|Figura Articulada| nendoroid , figma , good smile , sonic , super7 , anime heroes , figura articulada , figuras articuladas , tamashii , star wars , crash , link | nendoroid , figma , action figure , articulada , articuladas , articulado , poseable , figuarts | peluche , plush , building , buildable;" +
        "fc|Figura Mini de Videojuego| world of nintendo , super wind-ups , mario kart | world of nintendo | peluche , plush , playset , track set , pista , castle;" +
        "fc|Figura de Premio| banpresto , demon slayer , dragon ball , dragonball , one piece , one-punch , jujutsu , digimon , yu-gi-oh , yu yu hakusho , sailor moon , hunter x hunter , naruto , kirby , detective conan , spy x family , haikyu , gohan , bandai spirits , frieren , hatsune , astro boy , megumi , figure , nakayoshi | prize , banpresto , dxf , q posket , ichibansho , luminasta , senkozekkei , chronicle , cranenking | peluche , plush , figuarts , action figure , nendoroid , figma;" +
        "fc|Figura Articulada| the super mario bros movie , super mario , rocket raccoon , metroid , phoenix wright , capcom | action figure , articulada , articulado , figma , nendoroid | peluche , plush , building , buildable;" +
        "fc|Estatua y Diorama| | statue , estatua , estatuilla , artfx+ , diorama , premium format , vinyl idolz , figura de plomo , iron studio , iron studios , kotobukiya , sideshow | peluche , plush , building , buildable , minico;" +
        "fc|Blind Box y Miniatura| | sorpresa , domez , zoteki , metalfigs , mini figura , mini figuras , super warriors figure , shokugan | peluche , plush , building , buildable;" +
        "fc|Figura Articulada| | figuarts , revoltech , hot toys , mezco , mafex , joytoy , marvel universe , dc universe , marvel select , kenner , signature collection , blokees , play arts kai , playarts kai , chogokin , figura de accion , figuras de accion , action figure , articulada , articulado , articulable , mcfarlane , star wars , world box , ghostbusters , street fighter , masters of the universe , dc direct , neca , cazafantasmas , figma , jazwares , medicom , tamashii , d-arts , sh figuarts , s.h.figuarts , artfx , mattel , megahouse , justice league , maketoys , badcube , igear , toynami , play imaginative , sonic , escala 1 6 , one 12 | peluche , plush , playset , building , buildable , minico;" +
        "fc|Figura de Premio| | dxf , ichibansho , q posket , qposket , grandista , banpresto | peluche , plush , building , buildable , minico";

    static final LeadingNounRules REGLAS = new LeadingNounRules(VOCABULARIO, Map.of(
        "Figura Coleccionable", "fc"), "");
}

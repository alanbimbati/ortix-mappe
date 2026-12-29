package it.ortix.mappe.ui

/**
 * I pacchetti dei luoghi scrivono il genere in inglese («Coffee shop») e il codice di Vela lo usa come dato, per icone e filtri.
 * Qui cambia solo la scritta mostrata. Un genere non in elenco resta com'è.
 */
fun categoria(genere: String?): String? = if (genere == null || inglese()) genere else inItaliano(genere)

internal fun inItaliano(genere: String): String {
    val k = genere.trim().lowercase().replace('_', ' ')
    GENERI[k]?.let { return it }
    if (k.endsWith(" restaurant")) CUCINE[k.removeSuffix(" restaurant")]?.let { return "Ristorante $it" }
    return genere
}

private val CUCINE = mapOf(
    "italian" to "italiano", "chinese" to "cinese", "japanese" to "giapponese", "sushi" to "di sushi", "indian" to "indiano",
    "mexican" to "messicano", "thai" to "thailandese", "greek" to "greco", "seafood" to "di pesce", "vegetarian" to "vegetariano",
    "vegan" to "vegano", "pizza" to "pizzeria", "mediterranean" to "mediterraneo", "asian" to "asiatico", "french" to "francese",
    "spanish" to "spagnolo", "korean" to "coreano", "vietnamese" to "vietnamita", "turkish" to "turco", "american" to "americano",
    "fast food" to "fast food", "barbecue" to "di carne alla griglia", "sicilian" to "siciliano", "sardinian" to "sardo",
)

private val GENERI: Map<String, String> = """
address=Indirizzo|place=Luogo|house=Edificio|building=Edificio|city=Città|town=Città|village=Paese|hamlet=Frazione|suburb=Quartiere
neighbourhood=Quartiere|neighborhood=Quartiere|quarter=Quartiere|administrative=Comune|municipality=Comune|locality=Località
isolated dwelling=Località|farm=Fattoria|square=Piazza|residential=Strada|street=Strada|island=Isola|county=Provincia|state=Regione|country=Stato
restaurant=Ristorante|pizzeria=Pizzeria|cafe=Caffè|coffee shop=Caffè|bar=Bar|pub=Pub|wine bar=Enoteca|cocktail bar=Cocktail bar
fast food=Fast food|fast food restaurant=Fast food|ice cream=Gelateria|ice cream shop=Gelateria|bakery=Panificio|pastry shop=Pasticceria
confectionery=Pasticceria|dessert shop=Pasticceria|sandwich shop=Paninoteca|deli=Gastronomia|food court=Area ristoro|brewery=Birrificio|winery=Cantina
supermarket=Supermercato|grocery store=Alimentari|convenience=Alimentari|convenience store=Alimentari|greengrocer=Fruttivendolo|butcher=Macelleria
butcher shop=Macelleria|seafood=Pescheria|seafood market=Pescheria|farmers market=Mercato|marketplace=Mercato|mall=Centro commerciale
shopping mall=Centro commerciale|shopping center=Centro commerciale|department store=Grande magazzino|clothes=Abbigliamento
clothing store=Abbigliamento|shoes=Calzature|shoe store=Calzature|jewelry=Gioielleria|jewelry store=Gioielleria|bookstore=Libreria|books=Libreria
furniture=Mobili|furniture store=Mobili|hardware=Ferramenta|hardware store=Ferramenta|electronics=Elettronica|electronics store=Elettronica
florist=Fioraio|flower shop=Fioraio|toy store=Giocattoli|gift shop=Articoli da regalo|optician=Ottico|stationery=Cartoleria|kiosk=Edicola
newsagent=Edicola|tobacco=Tabaccheria|tobacco shop=Tabaccheria|pet store=Negozio per animali|bicycle=Biciclette|bicycle shop=Biciclette
bicycle parking=Parcheggio bici|sports store=Articoli sportivi|cosmetics=Profumeria|laundry=Lavanderia|dry cleaning=Lavanderia|shop=Negozio
pharmacy=Farmacia|drugstore=Parafarmacia|hospital=Ospedale|clinic=Ambulatorio|medical center=Centro medico|doctor=Medico|doctors=Medico
dentist=Dentista|veterinary=Veterinario|veterinarian=Veterinario|nursing home=Casa di riposo|laboratory=Laboratorio
bank=Banca|atm=Bancomat|post office=Ufficio postale|police=Polizia|police station=Polizia|fire station=Vigili del fuoco|town hall=Municipio
townhall=Municipio|courthouse=Tribunale|embassy=Ambasciata|library=Biblioteca|community center=Centro civico|public toilet=Bagno pubblico
toilets=Bagno pubblico|government office=Ufficio pubblico|cemetery=Cimitero|office=Ufficio|lawyer=Avvocato|accountant=Commercialista
insurance agency=Assicurazioni|real estate agency=Agenzia immobiliare|travel agency=Agenzia di viaggi
school=Scuola|primary school=Scuola primaria|elementary school=Scuola primaria|high school=Scuola superiore|preschool=Scuola dell'infanzia
kindergarten=Scuola dell'infanzia|university=Università|college=Istituto superiore|driving school=Autoscuola|language school=Scuola di lingue
hotel=Albergo|motel=Motel|hostel=Ostello|guest house=Affittacamere|bed and breakfast=Bed and breakfast|apartment=Appartamento|campground=Campeggio
camp site=Campeggio|resort=Villaggio turistico|holiday rental=Casa vacanze|alpine hut=Rifugio
gas station=Distributore|fuel=Distributore|charging station=Ricarica elettrica|ev charging station=Ricarica elettrica|parking=Parcheggio
parking lot=Parcheggio|car repair=Officina|auto repair shop=Officina|auto repair=Officina|car wash=Autolavaggio|car dealer=Concessionaria
car rental=Autonoleggio|taxi=Taxi|bus stop=Fermata bus|bus station=Autostazione|tram stop=Fermata tram|train station=Stazione
station=Stazione|subway station=Metropolitana|airport=Aeroporto|aerodrome=Aeroporto|ferry terminal=Traghetti|marina=Porto turistico
park=Parco|garden=Giardino|playground=Parco giochi|beach=Spiaggia|viewpoint=Punto panoramico|peak=Cima|lake=Lago|river=Fiume|forest=Bosco
nature reserve=Riserva naturale|national park=Parco nazionale|museum=Museo|art gallery=Galleria d'arte|gallery=Galleria d'arte|theater=Teatro
theatre=Teatro|movie theater=Cinema|cinema=Cinema|nightclub=Discoteca|casino=Casinò|zoo=Zoo|aquarium=Acquario|amusement park=Parco divertimenti
tourist attraction=Attrazione|attraction=Attrazione|monument=Monumento|memorial=Monumento|castle=Castello|ruins=Rovine
archaeological site=Sito archeologico|fountain=Fontana|tourist information=Informazioni turistiche|church=Chiesa|catholic church=Chiesa
place of worship=Luogo di culto|mosque=Moschea|synagogue=Sinagoga|monastery=Monastero|chapel=Cappella
gym=Palestra|fitness centre=Palestra|fitness center=Palestra|sports centre=Centro sportivo|sports center=Centro sportivo|stadium=Stadio
swimming pool=Piscina|golf course=Campo da golf|pitch=Campo sportivo|sports club=Società sportiva|spa=Centro benessere
beauty salon=Centro estetico|hair salon=Parrucchiere|hairdresser=Parrucchiere|barber shop=Barbiere|barber=Barbiere|nail salon=Centro unghie
""".trim().split('|', '\n').associate { it.substringBefore('=') to it.substringAfter('=') }

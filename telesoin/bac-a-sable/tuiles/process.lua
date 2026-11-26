-- Fond de carte du bac à sable (ADR-0097) : une seule couche « voies », classée pour le style de l'écran des routes, et
-- nommée (ADR-0124) : le nom de la voie, tel qu'OpenStreetMap le porte, s'affiche le long du tracé.
-- L'extrait ne contient que des voies carrossables; les nœuds (feux, arrêts) ne servent pas au fond de carte.
node_keys = {}

local classes = {
	motorway = "autoroute", motorway_link = "autoroute", trunk = "autoroute", trunk_link = "autoroute",
	primary = "principale", primary_link = "principale", secondary = "principale", secondary_link = "principale",
	tertiary = "collectrice", tertiary_link = "collectrice",
	residential = "locale", unclassified = "locale", living_street = "locale",
	service = "service"
}

function way_function()
	local classe = classes[Find("highway")]
	if classe == nil then return end
	Layer("voies", false)
	Attribute("classe", classe)
	local nom = Find("name")
	if nom ~= "" then Attribute("nom", nom) end
	if classe == "service" then MinZoom(13) elseif classe == "locale" then MinZoom(11) end
end

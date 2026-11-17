"""
Encodage des trames, protocole par protocole.

Ce module est le pendant *émetteur* des décodeurs du serveur : il produit les octets qu'un appareil
réel enverrait. C'est ce qui donne sa valeur au simulateur — si l'encodage et le décodage étaient
écrits ensemble, ils partageraient leurs erreurs et le test ne prouverait rien. Ils sont ici écrits
séparément, dans un autre langage, à partir des mêmes spécifications publiques :

* Bluetooth SIG — profils de santé GATT, valeurs au format IEEE-11073 (SFLOAT 16 bits,
  FLOAT 32 bits), octets de poids faible en premier ;
* Cayenne LPP — triplets canal / type / valeur, entiers signés de poids fort en premier ;
* Zigbee Cluster Library — grappe IAS Zone (0x0500), état sur seize bits.
"""

from datetime import datetime, timezone


# --------------------------------------------------------------------------- IEEE-11073

def sfloat(valeur: float, exposant: int) -> bytes:
    """
    SFLOAT sur seize bits : exposant signé sur quatre bits, mantisse signée sur douze bits.

    Ce n'est pas un flottant IEEE-754. La valeur vaut mantisse × 10^exposant, ce qui permet de
    transmettre « 36,5 °C » exactement plutôt qu'approximativement — un appareil médical ne doit pas
    introduire d'erreur d'arrondi dans la mesure qu'il rapporte.
    """
    mantisse = round(valeur / (10 ** exposant))
    if not -2048 <= mantisse <= 2047:
        raise ValueError(f"mantisse hors bornes pour {valeur} (exposant {exposant})")
    brut = ((exposant & 0x0F) << 12) | (mantisse & 0x0FFF)
    return brut.to_bytes(2, "little")


def float32(valeur: float, exposant: int) -> bytes:
    """FLOAT sur trente-deux bits : exposant signé sur huit bits, mantisse signée sur vingt-quatre."""
    mantisse = round(valeur / (10 ** exposant))
    if not -8388608 <= mantisse <= 8388607:
        raise ValueError(f"mantisse hors bornes pour {valeur} (exposant {exposant})")
    brut = ((exposant & 0xFF) << 24) | (mantisse & 0x00FFFFFF)
    return brut.to_bytes(4, "little")


def horodatage(instant: datetime) -> bytes:
    """Horodatage GATT : année sur deux octets, puis mois, jour, heure, minute, seconde."""
    utc = instant.astimezone(timezone.utc)
    return (utc.year.to_bytes(2, "little")
            + bytes([utc.month, utc.day, utc.hour, utc.minute, utc.second]))


# ------------------------------------------------------------------------- Cayenne LPP

def cayenne_temperature(canal: int, celsius: float) -> bytes:
    """Type 0x67 : deux octets signés, dixièmes de degré, poids fort en premier."""
    valeur = round(celsius * 10)
    return bytes([canal, 0x67]) + valeur.to_bytes(2, "big", signed=True)


def cayenne_presence(canal: int, present: bool) -> bytes:
    """Type 0x66 : un octet."""
    return bytes([canal, 0x66, 1 if present else 0])


def cayenne_accelerometre(canal: int, x: float, y: float, z: float) -> bytes:
    """Type 0x71 : trois axes, deux octets signés chacun, en millièmes de g."""
    trame = bytes([canal, 0x71])
    for axe in (x, y, z):
        trame += round(axe * 1000).to_bytes(2, "big", signed=True)
    return trame


# --------------------------------------------------------------------- Zigbee IAS Zone

def ias_zone(alarme1: bool = False, alarme2: bool = False, sabotage: bool = False,
             pile_faible: bool = False, defaut_supervision: bool = False) -> bytes:
    """
    État de zone sur seize bits, poids faible en premier.

    Les bits de service — sabotage, pile faible, défaut de supervision — comptent autant que
    l'alarme : un détecteur dont la pile est vide ne détecte plus rien, et c'est une information
    clinique, non une information technique.
    """
    etat = 0
    etat |= 0x0001 if alarme1 else 0
    etat |= 0x0002 if alarme2 else 0
    etat |= 0x0004 if sabotage else 0
    etat |= 0x0008 if pile_faible else 0
    etat |= 0x0010 if defaut_supervision else 0
    return etat.to_bytes(2, "little")

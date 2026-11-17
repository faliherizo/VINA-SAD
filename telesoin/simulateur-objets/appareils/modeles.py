"""
Appareils simulés : un objet par modèle du catalogue de la plateforme.

Chaque appareil produit la trame que son homologue réel enverrait, dans son protocole, avec ses
unités et ses conventions. Il ne « prépare » rien pour le serveur : c'est au serveur de décoder,
et c'est précisément ce qu'on cherche à éprouver.

Les valeurs sont tirées autour d'une base plausible, avec une dérive lente : une saturation qui
oscille entre 88 et 99 à chaque minute ne ressemble à aucun usager, et les alertes produites ne
diraient rien de ce qu'un vrai suivi produirait.
"""

from __future__ import annotations

import random
from dataclasses import dataclass, field
from datetime import datetime, timezone

from . import protocoles


@dataclass
class Trame:
    """Ce qu'un appareil envoie : sa charge, et les champs que le transport porte à côté."""

    numero_de_serie: str
    code_modele: str
    charge_hexadecimale: str | None = None
    champs: dict[str, str] = field(default_factory=dict)

    def corps(self) -> dict:
        corps = {
            "numeroDeSerie": self.numero_de_serie,
            "codeModele": self.code_modele,
            "champs": self.champs,
        }
        if self.charge_hexadecimale:
            corps["chargeHexadecimale"] = self.charge_hexadecimale
        return corps


class Appareil:
    """Appareil simulé. Sous-classe par famille de protocole."""

    code_modele: str = ""
    libelle: str = ""

    def __init__(self, numero_de_serie: str, aleatoire: random.Random | None = None) -> None:
        self.numero_de_serie = numero_de_serie
        self.hasard = aleatoire or random.Random()

    def mesurer(self, tendance: float = 0.0) -> Trame | None:
        """
        Produit une trame, ou `None` s'il n'y a rien à transmettre.

        `tendance` déplace la valeur autour de sa base : 0 pour un état stable, négatif pour une
        dégradation, positif pour une amélioration. C'est ce qui permet de rejouer un scénario
        clinique plutôt qu'une suite de valeurs sans histoire.

        `None` n'est pas une erreur : un appareil événementiel se tait quand rien ne se produit.
        Lui faire émettre une trame vide serait une infidélité au matériel réel — et c'est ce que
        faisait le pilulier, dont la trame sans événement était refusée par la plateforme, à juste
        titre : une trame qu'on ne sait pas interpréter signale un appareil mal apparié.
        """
        raise NotImplementedError

    def _maintenant(self) -> datetime:
        return datetime.now(timezone.utc)


# ---------------------------------------------------------------- Bluetooth — profils GATT

class Oxymetre(Appareil):
    """Oxymètre de pouls — caractéristique PLX Spot-Check (0x2A5E)."""

    code_modele = "BLE-OXYMETRE-GENERIQUE"
    libelle = "Oxymètre de pouls"

    def mesurer(self, tendance: float = 0.0) -> Trame:
        saturation = max(70, min(100, 97 + tendance + self.hasard.uniform(-1, 1)))
        pouls = max(40, min(160, 72 - tendance * 2 + self.hasard.uniform(-4, 4)))

        charge = (bytes([0x01])
                  + protocoles.sfloat(saturation, 0)
                  + protocoles.sfloat(pouls, 0)
                  + protocoles.horodatage(self._maintenant()))

        return Trame(self.numero_de_serie, self.code_modele, charge.hex(),
                     {"caracteristiqueGatt": "0x2A5E"})


class Balance(Appareil):
    """Balance — caractéristique Weight Measurement (0x2A9D), unités SI, pas de 5 g."""

    code_modele = "BLE-BALANCE-GENERIQUE"
    libelle = "Balance connectée"

    #: Poids de départ, autour duquel la mesure varie. Une balance qui rendrait un poids sans
    #: rapport d'un cycle à l'autre ne permettrait pas d'éprouver la règle de variation sur
    #: fenêtre — celle qui repère une décompensation cardiaque.
    poids_base: float = 78.0

    def mesurer(self, tendance: float = 0.0) -> Trame:
        # La tendance s'exprime ici en kilogrammes : une prise de poids est le signal d'une
        # décompensation cardiaque, et c'est le scénario qu'on veut pouvoir rejouer.
        poids = self.poids_base + tendance + self.hasard.uniform(-0.2, 0.2)
        brut = round(poids / 0.005)

        charge = (bytes([0x02])
                  + brut.to_bytes(2, "little")
                  + protocoles.horodatage(self._maintenant()))

        return Trame(self.numero_de_serie, self.code_modele, charge.hex(),
                     {"caracteristiqueGatt": "0x2A9D"})


class Thermometre(Appareil):
    """Thermomètre — caractéristique Temperature Measurement (0x2A1C), FLOAT 32 bits."""

    code_modele = "BLE-THERMO-GENERIQUE"
    libelle = "Thermomètre"

    def mesurer(self, tendance: float = 0.0) -> Trame:
        temperature = 36.8 - tendance * 0.3 + self.hasard.uniform(-0.2, 0.2)

        charge = (bytes([0x02])
                  + protocoles.float32(temperature, -1)
                  + protocoles.horodatage(self._maintenant()))

        return Trame(self.numero_de_serie, self.code_modele, charge.hex(),
                     {"caracteristiqueGatt": "0x2A1C"})


class Tensiometre(Appareil):
    """Tensiomètre — caractéristique Blood Pressure Measurement (0x2A35), en mmHg."""

    code_modele = "BLE-TENSIOMETRE-GENERIQUE"
    libelle = "Tensiomètre"

    def mesurer(self, tendance: float = 0.0) -> Trame:
        systolique = 128 - tendance * 3 + self.hasard.uniform(-6, 6)
        diastolique = 78 - tendance * 2 + self.hasard.uniform(-4, 4)
        moyenne = (systolique + 2 * diastolique) / 3

        charge = (bytes([0x02])
                  + protocoles.sfloat(systolique, 0)
                  + protocoles.sfloat(diastolique, 0)
                  + protocoles.sfloat(moyenne, 0)
                  + protocoles.horodatage(self._maintenant()))

        return Trame(self.numero_de_serie, self.code_modele, charge.hex(),
                     {"caracteristiqueGatt": "0x2A35"})


class Glucometre(Appareil):
    """
    Glucomètre — caractéristique Glucose Measurement (0x2A18).

    La concentration est transmise en mol/L avec le drapeau qui l'indique ; le serveur convertit en
    millimoles par litre. C'est le piège classique de ce profil, et le simulateur l'emprunte
    volontairement : si la conversion était fausse, la glycémie serait mille fois trop basse et
    aucune alerte ne se déclencherait jamais.
    """

    code_modele = "BLE-GLUCOMETRE-GENERIQUE"
    libelle = "Glucomètre"

    def mesurer(self, tendance: float = 0.0) -> Trame:
        glycemie = max(2.0, 6.4 - tendance * 0.8 + self.hasard.uniform(-0.6, 0.6))

        entete = bytes([0x06, 0x01, 0x00])
        charge = (entete
                  + protocoles.horodatage(self._maintenant())
                  + protocoles.sfloat(glycemie / 1000, -5)
                  + bytes([0x00]))

        return Trame(self.numero_de_serie, self.code_modele, charge.hex(),
                     {"caracteristiqueGatt": "0x2A18"})


# ------------------------------------------------------------------------ LoRaWAN — LPP

class CapteurDeMouvement(Appareil):
    """Capteur de mouvement LoRaWAN — charge Cayenne LPP."""

    code_modele = "LORA-MOUVEMENT-LPP"
    libelle = "Capteur de mouvement"

    def mesurer(self, tendance: float = 0.0) -> Trame:
        # Une tendance négative représente une personne qui bouge moins : c'est le signal d'un
        # déclin fonctionnel, et il se lit sur la présence bien plus que sur l'accélération.
        presence = self.hasard.random() > (0.15 + max(0.0, -tendance) * 0.2)

        charge = (protocoles.cayenne_presence(1, presence)
                  + protocoles.cayenne_temperature(2, 21.5 + self.hasard.uniform(-1.5, 1.5)))

        return Trame(self.numero_de_serie, self.code_modele, charge.hex(), {})


# ------------------------------------------------------------------------- Zigbee — IAS

class DetecteurDeChute(Appareil):
    """Détecteur de chute Zigbee — grappe IAS Zone (0x0500)."""

    code_modele = "ZIGBEE-CHUTE-IAS"
    libelle = "Détecteur de chute"

    def mesurer(self, tendance: float = 0.0) -> Trame:
        # Une chute reste rare, même chez une personne à risque : en produire à chaque cycle
        # donnerait une file d'alertes que personne ne lirait, et fausserait l'évaluation.
        chute = self.hasard.random() < (0.02 + max(0.0, -tendance) * 0.05)
        pile_faible = self.hasard.random() < 0.05

        charge = protocoles.ias_zone(alarme1=chute, pile_faible=pile_faible)

        # Le type de zone est déclaré : sans lui, le serveur doit le déduire du modèle, ce qu'il
        # sait faire — mais un capteur réel l'annonce, et le simulateur se doit d'être fidèle.
        return Trame(self.numero_de_serie, self.code_modele, charge.hex(),
                     {"typeZone": "CHUTE"})


# ---------------------------------------------------------------------- Cellulaire — JSON

class Pilulier(Appareil):
    """Pilulier cellulaire — JSON du fabricant, sans charge binaire."""

    code_modele = "CELL-PILULIER-JSON"
    libelle = "Pilulier connecté"

    def mesurer(self, tendance: float = 0.0) -> Trame | None:
        # L'adhésion se dégrade avec l'état : c'est ce qui rend le scénario réaliste, et ce qui
        # doit produire une alerte d'adhésion avant que la mesure clinique ne se dégrade.
        pris = self.hasard.random() > (0.1 + max(0.0, -tendance) * 0.15)

        if not pris:
            # Le compartiment n'a pas été ouvert : le pilulier ne dit rien. C'est l'absence de
            # trame qui porte l'information, et c'est l'échéance attendue du protocole qui la
            # relève — non une trame « il ne s'est rien passé ».
            #
            # Il en émettait une, réduite à son horodatage, que la plateforme refusait faute d'y
            # trouver un champ connu. Le refus était juste ; c'est la trame qui ne l'était pas.
            return None

        # Vocabulaire du fabricant, non celui de la plateforme : « compartiment ouvert » n'est pas
        # « médicament pris », et la fiche du modèle le dit — c'est l'ouverture qui est détectée,
        # jamais l'ingestion.
        champs = {
            "timestamp": self._maintenant().isoformat().replace("+00:00", "Z"),
            "event_type": "compartment_opened",
        }
        return Trame(self.numero_de_serie, self.code_modele, None, champs)


class BoutonDAlerte(Appareil):
    """Bouton d'alerte cellulaire — appel HTTPS direct, JSON de la plateforme."""

    code_modele = "CELL-CHUTE-WEBHOOK"
    libelle = "Bouton d'alerte"

    def mesurer(self, tendance: float = 0.0) -> Trame:
        appuye = self.hasard.random() < 0.03

        champs = {"priseA": self._maintenant().isoformat().replace("+00:00", "Z")}
        if appuye:
            champs["evenement"] = "CHUTE_DETECTEE"
        else:
            # Rien à signaler : le bouton envoie tout de même un battement, qui prouve qu'il est
            # vivant. Sans lui, un bouton à plat serait indiscernable d'un bouton jamais pressé.
            champs["parametre"] = "CHUTE_DETECTEE"
            champs["valeur"] = "0"
        return Trame(self.numero_de_serie, self.code_modele, None, champs)


CATALOGUE: dict[str, type[Appareil]] = {
    "oxymetre": Oxymetre,
    "balance": Balance,
    "thermometre": Thermometre,
    "tensiometre": Tensiometre,
    "glucometre": Glucometre,
    "mouvement": CapteurDeMouvement,
    "chute": DetecteurDeChute,
    "pilulier": Pilulier,
    "bouton": BoutonDAlerte,
}

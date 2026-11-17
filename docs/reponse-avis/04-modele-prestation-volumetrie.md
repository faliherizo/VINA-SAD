# Document 4 — Modèle de prestation, volumétrie et modèle commercial

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond aux sections 11 et 12 de l'avis.*

> **Aucun prix ne figure dans le présent document**, conformément aux sections 1 et 20 de votre avis.
> Nous y décrivons la structure du modèle commercial et les **inducteurs de coûts**, que votre section
> 6 et votre question 16 demandent de documenter.

---

## 4.1 Périmètre de la prestation intégrée

| Élément de la prestation (§11) | Assumé par | Précision |
|---|---|---|
| Accès à la plateforme SaaS | **Vina IT Solution** | Directement |
| Hébergement | **Vina IT Solution** | Infonuagique souverain au Québec, sous notre responsabilité contractuelle |
| Licences | **Vina IT Solution** | Licences d'intervenants ; aucun coût de licence pour les usagers et les proches aidants |
| Configuration | **Vina IT Solution** avec l'Établissement | Ateliers cliniques, protocoles, seuils, questionnaires, rôles |
| Objets connectés | Partenaire matériel | Déclaré (document 3) |
| Accessoires et consommables | Partenaire matériel | Bandelettes, brassards, piles, supports |
| Connectivité cellulaire | Partenaire / opérateur | Passerelles et cartes SIM incluses au forfait par usager |
| Relève en cas de panne de courant ou de réseau | Partenaire (matériel) + Vina (plateforme) | Passerelles sur batterie ; mémoire tampon ; retransmission |
| Gestion physique de l'inventaire | Partenaire logistique | Ou ressources de l'établissement, en variante |
| Gestion logique de l'inventaire et compteurs | **Vina IT Solution** | Voir 4.4 |
| Livraison, installation ou assistance à l'installation | Partenaire logistique / établissement | Voir document 3 |
| Plan d'implantation, formation, soutien technique et fonctionnel, soutien aux usagers, maintenance, mises à jour, extraction des données | **Vina IT Solution** | Voir documents 5 et 7 |
| Remplacement des équipements | Partenaire matériel | Depuis la réserve |
| Fin d'utilisation : fin du décompte par usager, récupération, désinfection, remise en circulation | Partenaire logistique, piloté par la plateforme | Chaque étape horodatée (document 3) |

**Mode de mise à disposition du matériel.** Conformément à votre intention de ne pas acquérir les
équipements de façon permanente, nous proposons un modèle **locatif par usager actif** : l'équipement
est mis à disposition pour la durée du suivi, le décompte s'arrête à la clôture de l'épisode, et
l'appareil est récupéré, désinfecté et remis en circulation pour un autre usager. L'Établissement ne
conserve aucun actif en fin de projet.

## 4.2 Structure du modèle commercial recommandé (question 16)

Pour une utilisation clinique de 12 à 14 mois, nous recommandons une structure en **quatre volets**,
sans engagement de volume minimal :

1. **Forfait de mise en place** — construction et configuration de la solution, adaptateurs
   d'appareils, environnements, essais, mise en service, formation initiale. Payé par jalons de
   livraison vérifiables plutôt qu'à l'avance.
2. **Abonnement mensuel par usager actif** — regroupant la licence de la plateforme, l'hébergement, la
   mise à disposition du matériel attribué, la connectivité, le soutien à l'usager et la logistique.
   **Le décompte démarre à l'activation du suivi et s'arrête à sa clôture**, au jour près : un usager
   retiré au troisième mois n'est pas facturé les mois suivants. C'est le mécanisme qui protège
   l'Établissement d'un pilote dont le recrutement serait plus lent que prévu.
3. **Licences d'intervenants** — en accès nominatifs ou concurrents, au choix de l'Établissement, avec
   ajustement en cours de projet. Aucun coût pour les usagers, les proches aidants et le personnel de
   RI ou de RPA.
4. **Services professionnels à la demande** — ateliers additionnels, protocoles supplémentaires,
   intégration au dossier clinique informatisé, rapports d'évaluation sur mesure. Facturés à l'usage
   réel, jamais forfaitisés d'avance.

**Ce que nous recommandons d'éviter pour un pilote** : un engagement de volume minimal, une durée
d'abonnement ferme dépassant la durée du pilote, une facturation par mesure transmise (qui pénalise
précisément les territoires mal connectés, donc l'Abitibi-Témiscamingue), et une clause de propriété du
fournisseur sur les données collectées.

## 4.3 Inducteurs de coûts

Les facteurs qui font réellement varier le coût d'un tel projet, par ordre d'importance décroissante :

| Rang | Inducteur | Effet |
|---|---|---|
| 1 | **Nombre d'usagers actifs simultanément** et durée moyenne de leur suivi | Détermine le parc matériel nécessaire, la connectivité et l'abonnement. C'est le pilote de coût dominant — bien davantage que le nombre d'usagers *recrutés* |
| 2 | **Combinaison d'objets connectés par usager** | Un usager avec quatre appareils coûte environ quatre fois le matériel d'un usager avec un seul. La conception des protocoles est donc une décision économique autant que clinique |
| 3 | **Logistique terrain** — distances, densité, taux de rotation des appareils | Facteur dominant en Abitibi-Témiscamingue. Chaque cycle attribution → récupération → désinfection → réattribution a un coût de déplacement |
| 4 | **Taux de rotation de la cohorte** | Un pilote où les usagers sortent tôt multiplie les cycles logistiques sans réduire le parc requis |
| 5 | **Réserve d'équipements** et délai de remplacement exigé | Un délai de remplacement court en région éloignée impose une réserve locale plus importante |
| 6 | **Nombre de protocoles et de clientèles** distincts | Effort de configuration et de validation clinique, effort de formation |
| 7 | **Nombre de licences d'intervenants** | Effet modéré |
| 8 | **Intégration au dossier clinique informatisé** | Optionnelle pour le pilote ; effort significatif si retenue |
| 9 | **Niveau de service exigé** (plage horaire du soutien, disponibilité) | Un soutien hors heures normales et en fin de semaine suppose une capacité réservée |
| 10 | **Consommables** (bandelettes de glycémie notamment) | Coût récurrent proportionnel à la fréquence de mesure prescrite |

**Effets de la volumétrie.** Le coût par usager décroît avec le volume sur le volet logiciel
(hébergement et licences), mais reste **quasi linéaire sur le matériel, la connectivité et la
logistique**. Une cohorte de 400 usagers n'offre donc pas d'économie d'échelle spectaculaire par
rapport à 250. À l'inverse, une cohorte nettement inférieure aux estimations pénalise surtout
l'amortissement du forfait de mise en place — raison pour laquelle nous recommandons de le traiter
séparément de l'abonnement.

## 4.4 Volumétrie (§12)

| Question de l'avis | Réponse |
|---|---|
| Nombre **minimal** d'usagers requis | **Aucun minimum contractuel.** La solution est exploitable dès le premier usager |
| Nombre **maximal** d'usagers pouvant être soutenu | Aucune limite d'architecture à l'échelle du présent projet. La contrainte réelle est logistique et matérielle, pas logicielle |
| Capacité de soutenir **environ 400 usagers** | Oui. Une cohorte de 400 usagers avec plusieurs mesures quotidiennes représente un volume que l'architecture absorbe très largement |
| Capacité maximale d'usagers **actifs simultanément** | Dimensionnée pour la cohorte cible avec une marge substantielle ; la montée au-delà se fait par ajout de ressources d'hébergement, sans changement d'architecture |
| Délais de **montée en charge** | Voir document 5 : premiers usagers dans les semaines suivant la mise en service, pleine capacité par vagues successives |
| Modalités d'**ajout ou de retrait** d'usagers | En continu, par un intervenant autorisé, sans intervention du fournisseur et sans délai |
| **Transfert d'un équipement** d'un usager à un autre | Pris en charge : désappariement, désinfection, réappariement ; l'historique demeure rattaché à l'usager d'origine (document 3) |
| Nombre recommandé d'**appareils de réserve** | De l'ordre de 10 à 15 % du parc actif par famille d'appareils ; à majorer en Abitibi-Témiscamingue, où le délai de remplacement dépend de la distance |
| **Volumes minimaux** de licences ou d'équipements | Aucun volume minimal imposé de notre part ; les seuils éventuels du partenaire matériel seront déclarés |
| Conséquences d'une volumétrie inférieure ou supérieure | Inférieure : seul le forfait de mise en place s'amortit sur moins d'usagers ; l'abonnement suit le volume réel. Supérieure : ajout d'usagers en continu, sous réserve du délai d'approvisionnement du matériel — qui est le seul vrai facteur limitant |

### Compteurs en temps réel exigés par l'avis

La plateforme affiche et extrait en temps réel, par établissement et pour l'ensemble du projet :

| Compteur | Précision |
|---|---|
| Usagers **uniques recrutés** depuis le début du projet | Dédoublonné, un usager recruté deux fois n'est compté qu'une fois |
| Usagers **actifs simultanément** | À l'instant présent et en série historique quotidienne |
| **Licences d'intervenants** | Attribuées, utilisées, et intervenants actifs au sens du document 7 |
| **Appareils actifs** | Par famille d'appareils et par établissement |
| **Appareils de réserve** | Disponibles, en désinfection, en réparation |
| **Appareils réattribués** | Nombre de cycles de réattribution, par appareil et globalement |

**Les six compteurs sont livrés**, consultables à l'écran, exportables et accessibles par interface de
programmation. Le décompte des licences distingue les postes ouverts, occupés, inutilisés et
suspendus ; les usagers, les proches aidants et le personnel des milieux de vie **n'occupent aucune
licence**, et cette règle est dans le code, non dans une clause.

## 4.5 Durée et sortie de projet

- **Durée d'utilisation clinique** : 12 à 14 mois après l'implantation, conformément à votre avis, avec
  possibilité de prolongation à la demande de l'Établissement.
- **Aucune clause de reconduction automatique** ne devrait s'appliquer à un pilote ; nous ne
  proposerons pas d'engagement au-delà de la période évaluée.
- **Réversibilité** : à la clôture, restitution intégrale des données de l'Établissement en formats
  ouverts et documentés, sans rétention ni frais d'extraction, puis destruction sécurisée attestée
  (document 6).
- **Retrait du matériel** : plan de récupération complet, désinfection, effacement sécurisé des données
  résidentes, attestation (document 3).

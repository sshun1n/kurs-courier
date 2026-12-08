"""Готовит список организаций для тестового сервера из выгрузки OpenStreetMap (Overpass API).

Запуск: python tools/osm_places.py shops.json amenity.json offices.json -o server/src/main/resources/places_nn.json

Берёт только объекты с названием, улицей и номером дома, приводит адрес к виду «ул. Минина, 3»,
определяет вид организации и группу товаров. Данные © участники OpenStreetMap, лицензия ODbL.
"""

import argparse
import json
import re

# Вид организации по тегам OSM: (ключ, значение) -> (подпись, группа товаров).
KINDS = {
    ("amenity", "cafe"): ("Кафе", "FOOD"),
    ("amenity", "restaurant"): ("Ресторан", "FOOD"),
    ("amenity", "fast_food"): ("Фастфуд", "FOOD"),
    ("amenity", "bar"): ("Бар", "FOOD"),
    ("amenity", "pub"): ("Паб", "FOOD"),
    ("amenity", "pharmacy"): ("Аптека", "PHARMACY"),
    ("amenity", "clinic"): ("Клиника", "PHARMACY"),
    ("amenity", "dentist"): ("Стоматология", "PHARMACY"),
    ("amenity", "veterinary"): ("Ветклиника", "PHARMACY"),
    ("amenity", "bank"): ("Банк", "OFFICE"),
    ("amenity", "post_office"): ("Почта", "OFFICE"),
    ("amenity", "kindergarten"): ("Детский сад", "SERVICE"),
    ("amenity", "library"): ("Библиотека", "OFFICE"),
    ("shop", "supermarket"): ("Супермаркет", "RETAIL"),
    ("shop", "convenience"): ("Продукты", "RETAIL"),
    ("shop", "bakery"): ("Пекарня", "FOOD"),
    ("shop", "confectionery"): ("Кондитерская", "FOOD"),
    ("shop", "butcher"): ("Мясная лавка", "FOOD"),
    ("shop", "alcohol"): ("Алкомаркет", "RETAIL"),
    ("shop", "florist"): ("Цветы", "RETAIL"),
    ("shop", "clothes"): ("Одежда", "RETAIL"),
    ("shop", "shoes"): ("Обувь", "RETAIL"),
    ("shop", "beauty"): ("Салон красоты", "SERVICE"),
    ("shop", "hairdresser"): ("Парикмахерская", "SERVICE"),
    ("shop", "cosmetics"): ("Косметика", "RETAIL"),
    ("shop", "chemist"): ("Бытовая химия", "RETAIL"),
    ("shop", "pet"): ("Зоомагазин", "RETAIL"),
    ("shop", "books"): ("Книги", "RETAIL"),
    ("shop", "stationery"): ("Канцтовары", "OFFICE"),
    ("shop", "electronics"): ("Электроника", "RETAIL"),
    ("shop", "mobile_phone"): ("Салон связи", "RETAIL"),
    ("shop", "hardware"): ("Хозтовары", "RETAIL"),
    ("shop", "doityourself"): ("Стройтовары", "RETAIL"),
    ("shop", "optician"): ("Оптика", "PHARMACY"),
    ("shop", "car_repair"): ("Автосервис", "SERVICE"),
    ("shop", "car_parts"): ("Автозапчасти", "SERVICE"),
}

# Сокращения типов улиц: как пишут адреса в России.
STREET_TYPES = [
    ("улица", "ул."),
    ("проспект", "пр-т"),
    ("переулок", "пер."),
    ("площадь", "пл."),
    ("шоссе", "ш."),
    ("набережная", "наб."),
    ("бульвар", "б-р"),
    ("проезд", "пр-д"),
    ("микрорайон", "мкр"),
]


def kind_of(tags):
    """Подпись и группа товаров; неизвестные виды получают общую подпись по ключу."""
    for key in ("amenity", "shop"):
        if (key, tags.get(key)) in KINDS:
            return KINDS[(key, tags[key])]
    if "office" in tags:
        return "Офис", "OFFICE"
    if "craft" in tags:
        return "Мастерская", "SERVICE"
    if "shop" in tags:
        return "Магазин", "RETAIL"
    return None


def short_street(street):
    """«Большая Покровская улица» и «улица Минина» превращаются в «ул. Большая Покровская» и «ул. Минина»."""
    for full, short in STREET_TYPES:
        if re.search(rf"(^|\s){full}(\s|$)", street, flags=re.IGNORECASE):
            rest = re.sub(rf"(^|\s){full}(\s|$)", " ", street, flags=re.IGNORECASE).strip()
            return f"{short} {rest}"
    return street


def coordinates(element):
    """Точки дают координаты сразу, здания и участки — через центр."""
    if "lat" in element:
        return element["lat"], element["lon"]
    center = element.get("center")
    return (center["lat"], center["lon"]) if center else None


def convert(paths):
    """Организации без повторов по названию и адресу."""
    seen = set()
    places = []
    for path in paths:
        with open(path, encoding="utf-8") as file:
            elements = json.load(file).get("elements", [])
        for element in elements:
            tags = element.get("tags", {})
            kind = kind_of(tags)
            point = coordinates(element)
            if not kind or not point:
                continue
            address = f"{short_street(tags['addr:street'])}, {tags['addr:housenumber']}"
            key = (tags["name"].strip().lower(), address.lower())
            if key in seen:
                continue
            seen.add(key)
            places.append({
                "n": tags["name"].strip(),
                "k": kind[0],
                "g": kind[1],
                "a": address,
                "lat": round(point[0], 6),
                "lon": round(point[1], 6),
            })
    return places


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("inputs", nargs="+", help="JSON-ответы Overpass API")
    parser.add_argument("-o", "--output", required=True, help="куда записать список для приложения")
    args = parser.parse_args()
    places = convert(args.inputs)
    with open(args.output, "w", encoding="utf-8") as file:
        json.dump(places, file, ensure_ascii=False, separators=(",", ":"))
    groups = {}
    for place in places:
        groups[place["g"]] = groups.get(place["g"], 0) + 1
    print(f"{len(places)} организаций: {groups}")


if __name__ == "__main__":
    main()

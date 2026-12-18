#!/bin/sh
set -e
BASE_PWD="$PWD"
FLOWABLE_VERSION=${1:-6.8.1}

echo "Initializing for version $FLOWABLE_VERSION"

mkdir -p "$BASE_PWD/assets" && rm -f "$BASE_PWD"/assets/*.original

ROOT="$BASE_PWD/../.."

echo "Building Flowable IDM and Modeler"
cd "$ROOT"
mvn -T 1C clean install -DskipTests -Pui,distro \
    -pl modules/flowable-ui/flowable-ui-idm-app,modules/flowable-ui/flowable-ui-modeler-app -am

cp modules/flowable-ui/flowable-ui-idm-app/target/flowable-idm.war "$BASE_PWD/assets/flowable-idm.war.original"
cp modules/flowable-ui/flowable-ui-modeler-app/target/flowable-modeler.war "$BASE_PWD/assets/flowable-modeler.war.original"

cd "$BASE_PWD"

echo "Building Docker image for version: $FLOWABLE_VERSION"

docker build -t adito/flowable:$FLOWABLE_VERSION --load .

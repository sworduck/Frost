import QtQuick 2.6
Rectangle {
    width: 360
    height: 800
    color: "#112b30"
    Column {
        anchors.centerIn: parent
        spacing: 24
        Repeater {
            model: ["F R O S T", "Kotlin/Native  ×  Qt Quick", previousSong, "↓", song, number + " / " + total, "KMP   ✓"]
            Text {
                anchors.horizontalCenter: parent.horizontalCenter
                text: modelData
                font.pixelSize: index === 4 ? 32 : 19
                color: index === 4 ? "white" : "#b8e4d7"
            }
        }
    }
}

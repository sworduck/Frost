#include <QtQuick>
#include <QMediaPlayer>
#include "libfrost_api.h"

int main(int argc, char **argv) {
    QGuiApplication app(argc, argv);
    auto api = libfrost_symbols();
    auto &dial = api->kotlin.root;
    auto current = [&]() {
        auto raw = dial.title(dial.track());
        auto value = QString::fromUtf8(raw);
        api->DisposeString(raw);
        return value;
    };
    auto first = current();
    dial.touch(0, 660, 1222);
    auto action = dial.touch(2, 660, 1222);
    auto second = current();
    qInfo() << "KMP:" << first << action << second << dial.track() << dial.count();
    if (first != QStringLiteral("Первый снег") || action != 2 || dial.track() != 1 ||
        second != QStringLiteral("Лёд и звёзды") || dial.count() != 3) return 2;
    QMediaPlayer player;
    player.setMuted(true);
    player.setMedia(QUrl::fromLocalFile(QDir::current().filePath("silence.wav")));
    player.play();
    QQuickView view;
    auto context = view.rootContext();
    context->setContextProperty("song", second);
    context->setContextProperty("previousSong", first);
    context->setContextProperty("number", dial.track()+1);
    context->setContextProperty("total", dial.count());
    view.setResizeMode(QQuickView::SizeRootObjectToView);
    view.setSource(QUrl::fromLocalFile(QDir::current().filePath("Probe.qml")));
    if (view.status() != QQuickView::Ready) return 3;
    view.showFullScreen();
    QTimer::singleShot(1900, [&] {
        auto image = view.grabWindow();
        printf("KMP PASS: %s -> %s (%d/%d), frame %dx%d, audio %lld/%lld ms, error %d\n",
               qPrintable(first), qPrintable(second), dial.track()+1, dial.count(),
               image.width(), image.height(), player.position(), player.duration(), int(player.error()));
        if (player.position() <= 0 || player.error() != QMediaPlayer::NoError) {
            fprintf(stderr, "%s\n", qPrintable(player.errorString()));
            app.exit(5);
            return;
        }
        app.exit(image.save("probe.png") ? 0 : 4);
    });
    return app.exec();
}



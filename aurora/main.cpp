#include <QtQuick>
#include <QMediaPlayer>
#include <QSoundEffect>
#include <QMediaMetaData>
#include <QtConcurrent>
#include "cover.h"
#include "libfrost_api.h"

static auto api = libfrost_symbols();
static auto &dial = api->kotlin.root;
static QString rootPath() {
    return qEnvironmentVariableIsSet("FROST_ASSETS") ? QString::fromUtf8(qgetenv("FROST_ASSETS"))
        : QStringLiteral("/usr/share/org.snowdial.Frost/assets");
}

class Panel final : public QQuickPaintedItem {
    QSettings prefs;
    QMediaPlayer player;
    QStringList paths;
    QImage skins[3];
    QTimer volumeTip, animation;
    QSoundEffect tick;
    QElapsedTimer clock;
    QVector<int> fx;
    QImage cover;
    int generation=0;
    void animate() {
        auto raw=dial.effects(clock.elapsed());
        auto tokens=QByteArray(raw).split(' ');
        api->DisposeString(raw);
        fx.clear();
        for(const auto &s:tokens) fx.append(s.toInt());
        update();
    }
    void readCover(const QString &path) {
        cover=QImage();
        auto job=new QFutureWatcher<QImage>(this);
        int request=++generation;
        connect(job,&QFutureWatcher<QImage>::finished,this,[this,request,job]{
            if (request==generation && !job->result().isNull()) {
                cover=job->result();
                update();
            }
            job->deleteLater();
        });
        job->setFuture(QtConcurrent::run(Art::read,path));
    }
    void paintFx(QPainter *p) {
        if(fx.size()<5) return;
        p->save();
        p->setPen(Qt::NoPen);
        qreal depth=fx[4]/100.;
        if(depth>0) {
            QPointF pt(fx[1],fx[2]);
            int r=fx[3];
            QPainterPath cap;
            cap.addEllipse(pt,r,r);
            p->save();
            p->setClipPath(cap,Qt::IntersectClip);
            p->translate(pt+QPointF(0,7*depth));
            p->scale(1-.034*depth,1-.034*depth);
            p->drawImage(-pt,skins[skin]);
            p->restore();
            pt.ry()-=22;
            QRadialGradient shade(pt,r*1.3);
            shade.setColorAt(0,QColor(5,13,33,int(82*depth)));
            shade.setColorAt(.66,QColor(5,13,33,int(51*depth)));
            shade.setColorAt(1,Qt::transparent);
            p->setBrush(shade);
            p->drawEllipse(pt,r*1.3,r*1.3);
        }
        QLinearGradient g(fx[0]-165,836,fx[0]+165,904);
        g.setColorAt(0,Qt::transparent);
        g.setColorAt(.37,QColor(255,255,255,18));
        g.setColorAt(.47,QColor(255,246,220,49));
        g.setColorAt(.54,QColor(255,255,255,10));
        g.setColorAt(1,Qt::transparent);
        p->fillRect(QRect(0,0,887,1774),g);
        for(int i=5;i+3<fx.size();i+=4) {
            int x=fx[i],y=fx[i+1],r=fx[i+2];
            p->setBrush(QColor(255,255,255,fx[i+3]));
            if(skin==0) p->drawRect(x-r,y-r,2*r,2*r);
            else p->drawEllipse(QPoint(x,y),r,r);
        }
        p->restore();
    }
    QString notice;
    QString commands;
    int skin = 0;
    qreal factor() const { return qMin(width()/887.,height()/1774.); }
    QPointF origin() const { return {(width()-887*factor())/2,(height()-1774*factor())/2}; }
    void refresh() {
        skin=dial.theme();
        const auto raw=dial.frame(player.position(),player.duration(),
            player.state()==QMediaPlayer::PlayingState,volumeTip.isActive());
        commands=QString::fromUtf8(raw);
        api->DisposeString(raw);
        update();
    }
    void load(bool play) {
        prefs.setValue("track",dial.track());
        readCover(paths.at(dial.track()));
        player.setMedia(QUrl::fromLocalFile(paths.at(dial.track())));
        if (play) player.play();
    }
    void scan() {
        const auto folder=QStandardPaths::writableLocation(QStandardPaths::MusicLocation);
        if (folder.isEmpty()) return;
        QDirIterator it(folder,{"*.mp3","*.ogg","*.wav","*.flac","*.m4a"},QDir::Files,QDirIterator::Subdirectories);
        while(it.hasNext()) {
            auto path=it.next();
            if (!paths.contains(path)) {
                paths << path;
                dial.appendSong(QFileInfo(path).completeBaseName().toUtf8().constData());
            }
        }
    }
    void message(const QString &s) {
        notice=s;
        QTimer::singleShot(2400,this,[this]{notice.clear(); refresh();});
        refresh();
    }
    void handle(QMouseEvent *e,int phase) {
        const auto point=(e->localPos()-origin())/factor();
        input(phase,point.x(),point.y());
        e->accept();
    }
    void mousePressEvent(QMouseEvent *e) override { handle(e,0); }
    void mouseMoveEvent(QMouseEvent *e) override { handle(e,1); }
    void mouseReleaseEvent(QMouseEvent *e) override { handle(e,2); }
public:
    explicit Panel(QQuickItem *parent):QQuickPaintedItem(parent) {
        setAcceptedMouseButtons(Qt::LeftButton);
        clock.start();
        tick.setSource(QUrl::fromLocalFile(rootPath()+"/click.wav"));
        dial.setClicks(prefs.value("clicks",true).toBool());
        connect(&animation,&QTimer::timeout,this,[this]{
            if(window() && window()->isExposed()) animate();
        });
        animation.start(40);
        connect(&player,static_cast<void(QMediaObject::*)()>(&QMediaObject::metaDataChanged),this,[this]{
            if (cover.isNull() && player.currentMedia().canonicalUrl().toLocalFile()==paths.at(dial.track())) {
                cover=player.metaData(QMediaMetaData::CoverArtImage).value<QImage>();
                update();
            }
        });
        const QStringList names={"Polar","Ruby","Taiga"};
        for(int i=0;i<3;i++) {
            skins[i].load(rootPath()+"/skins/"+names[i]+".png");
            paths << rootPath()+"/"+QString::number(i)+".ogg";
        }
        dial.restoreTheme(prefs.value("skin",0).toInt());
        dial.setLevel(prefs.value("volume",75).toInt());
        if (prefs.value("library",false).toBool()) scan();
        dial.selectSong(qBound(0,prefs.value("track",0).toInt(),paths.size()-1));
        volumeTip.setSingleShot(true);
        connect(&volumeTip,&QTimer::timeout,this,[this]{refresh();});
        player.setNotifyInterval(250);
        player.setVolume(dial.level());
        connect(&player,&QMediaPlayer::positionChanged,this,[this]{refresh();});
        connect(&player,&QMediaPlayer::durationChanged,this,[this]{refresh();});
        connect(&player,&QMediaPlayer::stateChanged,this,[this]{refresh();});
        connect(&player,&QMediaPlayer::mediaStatusChanged,this,[this](QMediaPlayer::MediaStatus status){
            if (status==QMediaPlayer::EndOfMedia) {dial.nextSong(); load(true);}
            if (status==QMediaPlayer::InvalidMedia) message("Ошибка чтения аудио");
        });
        load(false);
        refresh();
    }
    void input(int phase,double x,double y) {
        auto now=clock.elapsed();
        auto before=dial.menu();
        dial.feedback(phase,x,y,now);
        int action=dial.touch(phase,x,y);
        if(dial.shouldClick(now,action==3 || (phase==1 && before!=dial.menu()))) {
            tick.setVolume(dial.level()*.006);
            tick.play();
        }
        animate();
        switch(action) {
        case 1:
            if(player.state()==QMediaPlayer::PlayingState) player.pause(); else player.play();
            break;
        case 2: load(true); break;
        case 3: player.setVolume(dial.level()); prefs.setValue("volume",dial.level()); volumeTip.start(1100); break;
        case 4:
            prefs.setValue("library",true);
            scan();
            if(paths.size()>3) {dial.selectSong(3); load(true);}
            else message("Папка «Музыка» пуста");
            break;
        case 6: prefs.setValue("clicks",dial.clicks()); break;
        case 5: prefs.setValue("skin",dial.theme()); prefs.sync(); break;
        default: if(action>=1000) player.setPosition(player.duration()*(action-1000)/1000);
        }
        refresh();
    }
    bool hasArt() const { return !cover.isNull(); }
    bool clickReady() const { return tick.status()==QSoundEffect::Ready; }
    int position() const {return int(player.position());}
    void paint(QPainter *p) override {
        p->fillRect(boundingRect(),QColor("#111a25"));
        p->translate(origin());
        p->scale(factor(),factor());
        p->setRenderHints(QPainter::Antialiasing | QPainter::SmoothPixmapTransform);
        const QRect bounds[]={{29,76,828,1621},{25,78,835,1632},{40,40,806,1692}};
        const int radius[]={91,77,64};
        QPainterPath clip;
        clip.addRoundedRect(bounds[skin],radius[skin],radius[skin]);
        p->setClipPath(clip);
        p->drawImage(0,0,skins[skin]);
        for(const auto &line:commands.split('\n',QString::SkipEmptyParts)) {
            const auto v=line.split(' ');
            auto n=[&](int i){return v.at(i).toInt();};
            int x=n(1),y=n(2),w=n(3),h=n(4);
            if(v[0]=="I") {
                QRect area(n(5),n(6),n(7),n(8));
                p->drawImage(area,skins[skin],QRect(x,y,w,h));
                if(!cover.isNull()) {
                    int edge=qMin(area.width(),area.height());
                    QRect square(QPoint(),cover.size().scaled(edge,edge,Qt::KeepAspectRatio));
                    square.moveCenter(area.center());
                    p->save();
                    if(skin!=1) p->fillRect(area,QColor(4,25,40,101));
                    QPainterPath mask;
                    mask.addRoundedRect(square,12,12);
                    p->setClipPath(mask,Qt::IntersectClip);
                    p->drawImage(square,cover);
                    p->restore();
                }
                continue;
            }
            QColor color("#"+v[5]);
            if (v[0]=="R") {
                p->setPen(Qt::NoPen);
                p->setBrush(color);
                p->drawRoundedRect(QRect(x,y,w,h),n(6),n(6));
            } else {
                QFont font(skin==0 ? "monospace" : "sans-serif");
                font.setBold(n(6));
                font.setPixelSize(w);
                const auto text=v.mid(7).join(" ");
                int tw=QFontMetrics(font).width(text);
                if(tw>h) font.setPixelSize(qMax(w*3/4,w*h/tw));
                p->setFont(font);
                p->setPen(color);
                p->drawText(QRect(x-h/2,y-w,h,w*2),Qt::AlignCenter,QFontMetrics(font).elidedText(text,Qt::ElideRight,h));
            }
        }
        paintFx(p);
        if(!notice.isEmpty()) {
            p->fillRect(QRect(90,790,706,90),QColor("#112b30"));
            p->setPen(Qt::white);
            QFont f; f.setPixelSize(40); p->setFont(f);
            p->drawText(QRect(90,790,706,90),Qt::AlignCenter,notice);
        }
    }
};

int main(int argc,char **argv) {
    QGuiApplication app(argc,argv);
    app.setOrganizationName("org.snowdial");
    app.setApplicationName("Frost");
    QQuickWindow view;
    auto panel=new Panel(view.contentItem());
    auto resize=[&]{panel->setWidth(view.width()); panel->setHeight(view.height());};
    QObject::connect(&view,&QQuickWindow::widthChanged,resize);
    QObject::connect(&view,&QQuickWindow::heightChanged,resize);
    view.showFullScreen();
    resize();
#ifdef FROST_TEST
    auto tap=[&](int y){panel->input(0,443,y); panel->input(2,443,y);};
    QTimer::singleShot(800,[&]{ panel->input(0,680,1222); panel->input(2,680,1222); });
    QTimer::singleShot(2400,[&]{
        view.grabWindow().save("Polar.png");
        tap(980); tap(315); tap(405);
    });
    QTimer::singleShot(3400,[&]{
        view.grabWindow().save("Ruby.png");
        tap(1000); tap(330); tap(525);
    });
    QTimer::singleShot(4600,[&]{
        view.grabWindow().save("Taiga.png");
        printf("Theme=%d position=%d ms\n",dial.theme(),panel->position());
        printf("Cover=%d Click=%d\n",panel->hasArt(),panel->clickReady());
        if(dial.theme()!=2 || !panel->hasArt() || !panel->clickReady() || panel->position()<2200) {app.exit(1);return;}
        panel->input(0,443,1335);
    });
    QTimer::singleShot(5100,[&]{
        view.grabWindow().save("Pressed.png");
        panel->input(2,443,1335);
        tap(1090);
        panel->input(0,205,1335);panel->input(2,205,1335);
    });
    QTimer::singleShot(6100,[&]{
        printf("Fallback=%d\n",!panel->hasArt());
        app.exit(panel->hasArt()?1:0);
    });
#endif
    return app.exec();
}

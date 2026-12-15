package wa

import (
	"os"
	"context"
	"database/sql"
	"errors"

	"go.mau.fi/whatsmeow"
	"go.mau.fi/whatsmeow/proto/waE2E"
	"go.mau.fi/whatsmeow/store/sqlstore"
	"go.mau.fi/whatsmeow/types"
	"go.mau.fi/whatsmeow/types/events"
	"google.golang.org/protobuf/proto"
	_ "modernc.org/sqlite"
)

type Events interface {
	Code(qr string)
	Ready()
	Note(msg string)
}

var cli *whatsmeow.Client
var bg = context.Background()

func Start(dir string, e Events) error {
	if cli != nil {
		cli.Disconnect()
	}
	db, err := sql.Open("sqlite", "file:"+dir+"/wa.db?_pragma=foreign_keys(1)&_pragma=busy_timeout(10000)")
	if err != nil {
		return err
	}
	c := sqlstore.NewWithDB(db, "sqlite3", nil)
	if err = c.Upgrade(bg); err != nil {
		return err
	}
	dev, err := c.GetFirstDevice(bg)
	if err != nil {
		return err
	}
	cli = whatsmeow.NewClient(dev, nil)
	cli.AddEventHandler(func(v any) {
		switch v.(type) {
		case *events.Connected:
			e.Ready()
		case *events.LoggedOut:
			e.Note("Tautan diputus. Buka ulang aplikasi.")
		}
	})
	if cli.Store.ID == nil {
		ch, err := cli.GetQRChannel(bg)
		if err != nil {
			return err
		}
		go func() {
			for i := range ch {
				if i.Event == "code" {
					e.Code(i.Code)
				} else if i.Event != "success" {
					e.Note("Waktu tautan habis. Buka ulang aplikasi.")
				}
			}
		}()
	}
	return cli.Connect()
}

func Pair(phone string) (string, error) {
	if cli == nil {
		return "", errors.New("belum siap")
	}
	return cli.PairPhone(bg, phone, true, whatsmeow.PairClientChrome, "Chrome (Linux)")
}

func Send(path string, thumb []byte, caption string, video bool, w, h, secs int32) error {
	if cli == nil || !cli.IsLoggedIn() {
		return errors.New("WhatsApp belum tersambung")
	}
	data, err := os.ReadFile(path)
	if err != nil {
		return err
	}
	kind := whatsmeow.MediaImage
	if video {
		kind = whatsmeow.MediaVideo
	}
	u, err := cli.Upload(bg, data, kind)
	if err != nil {
		return err
	}
	data = nil
	m := &waE2E.Message{}
	if video {
		m.VideoMessage = &waE2E.VideoMessage{URL: &u.URL, DirectPath: &u.DirectPath, MediaKey: u.MediaKey, FileEncSHA256: u.FileEncSHA256, FileSHA256: u.FileSHA256, FileLength: &u.FileLength, Mimetype: proto.String("video/mp4"), Caption: &caption, JPEGThumbnail: thumb, Seconds: proto.Uint32(uint32(secs)), Width: proto.Uint32(uint32(w)), Height: proto.Uint32(uint32(h))}
	} else {
		m.ImageMessage = &waE2E.ImageMessage{URL: &u.URL, DirectPath: &u.DirectPath, MediaKey: u.MediaKey, FileEncSHA256: u.FileEncSHA256, FileSHA256: u.FileSHA256, FileLength: &u.FileLength, Mimetype: proto.String("image/jpeg"), Caption: &caption, JPEGThumbnail: thumb, Width: proto.Uint32(uint32(w)), Height: proto.Uint32(uint32(h))}
	}
	_, err = cli.SendMessage(bg, types.StatusBroadcastJID, m)
	return err
}
